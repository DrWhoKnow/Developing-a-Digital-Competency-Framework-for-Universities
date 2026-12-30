package vn.edu.competency;

import static vn.edu.competency.FrameworkQueries.currentOf;

import java.sql.Types;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Đề xuất thêm, sửa, xóa tiêu chí cho một hay nhiều nhóm. Đề xuất đã duyệt được đưa vào bản nháp của từng nhóm;
 * ban hành vẫn đi qua bản nháp.
 */
@Repository
class Proposals {

    record Content(String kind, String areaCode, String key, String name, Integer points, String ref, String quote,
                   List<Long> groups) {}
    /** draft: phiên bản nháp của nhóm đã nhận đề xuất; trống: chưa đưa vào. */
    record Target(long group, String draft) {}
    /** status APPLIED: mọi nhóm còn lại đều đã đưa vào bản nháp. */
    record Proposal(long id, String kind, String areaCode, String key, String name, Integer points,
                    String ref, String quote, String note, String source, String status, List<Target> targets) {}
    record Criterion(long group, String key, String areaCode, String name, int maxPoints) {}
    record Area(long group, String code, String name, String icon, String color) {}
    /** Tổng điểm của nhóm nếu đưa các đề xuất đã duyệt vào; draft: tính trên bản nháp đang có. */
    record Total(long group, int total, String draft) {}
    record Board(List<Proposal> proposals, List<Criterion> criteria, List<Area> areas, List<Total> totals) {}

    private record Row(long id, String kind, String areaCode, String skillKey, String name, Integer points,
                       String ref, String quote, String note, String source, String status, long groupId, String draft) {}
    private record Base(String skillKey, int maxPoints) {}

    private final JdbcClient db;
    private final Drafts drafts;
    private final Groups groups;

    Proposals(JdbcClient db, Drafts drafts, Groups groups) {
        this.db = db;
        this.drafts = drafts;
        this.groups = groups;
    }

    Board board() {
        var criteria = new ArrayList<Criterion>();
        var areas = new ArrayList<Area>();
        var proposals = list();
        var totals = new ArrayList<Total>();
        for (var group : groups.list()) {
            long g = group.id();
            criteria.addAll(db.sql("""
                    SELECT %d AS "group", c.skill_key AS key, a.code AS area_code, c.name, c.max_points
                    FROM criterion c JOIN area a ON a.id = c.area_id WHERE a.version_id = %s
                    ORDER BY a.position, c.position""".formatted(g, currentOf(g))).query(Criterion.class).list());
            areas.addAll(db.sql("""
                    SELECT %d AS "group", code, name, icon, group_code AS color
                    FROM area WHERE version_id = %s ORDER BY position""".formatted(g, currentOf(g))).query(Area.class).list());
            totals.add(total(g, proposals));
        }
        return new Board(proposals, criteria, areas, totals);
    }

    private List<Proposal> list() {
        var found = new LinkedHashMap<Long, Proposal>();
        // Bỏ nhóm đã ẩn và nhóm đã ban hành đề xuất; không còn nhóm nào thì đề xuất không hiện nữa.
        db.sql("""
                SELECT p.id, p.kind, p.area_code, p.skill_key, p.name, p.points, p.ref, p.quote, p.note, p.source, p.status,
                       pg.group_id, v.label AS draft
                FROM proposal p JOIN proposal_group pg ON pg.proposal_id = p.id
                JOIN staff_group g ON g.id = pg.group_id AND g.active
                LEFT JOIN framework_version v ON v.id = pg.applied_version_id
                WHERE v.published_at IS NULL ORDER BY p.id, pg.group_id""").query(Row.class).list().forEach(r ->
                found.computeIfAbsent(r.id(), id -> new Proposal(id, r.kind(), r.areaCode(), r.skillKey(), r.name(), r.points(),
                        r.ref(), r.quote(), r.note(), r.source(), r.status(), new ArrayList<>()))
                        .targets().add(new Target(r.groupId(), r.draft())));
        return found.values().stream().map(p -> p.targets().stream().allMatch(t -> t.draft() != null)
                ? new Proposal(p.id(), p.kind(), p.areaCode(), p.key(), p.name(), p.points(), p.ref(), p.quote(), p.note(),
                        p.source(), "APPLIED", p.targets())
                : p).toList();
    }

    private Total total(long group, List<Proposal> proposals) {
        var draft = drafts.find(group);
        String version = draft.isPresent()
                ? "(SELECT id FROM framework_version WHERE published_at IS NULL AND group_id = " + group + ")"
                : currentOf(group);
        var base = new HashMap<String, Integer>();
        db.sql("SELECT c.skill_key, c.max_points FROM criterion c JOIN area a ON a.id = c.area_id WHERE a.version_id = " + version)
                .query(Base.class).list().forEach(b -> base.put(b.skillKey(), b.maxPoints()));
        int total = base.values().stream().mapToInt(Integer::intValue).sum();
        for (var p : proposals) {
            if (!p.status().equals("APPROVED") || p.targets().stream().noneMatch(t -> t.group() == group && t.draft() == null)) {
                continue;
            }
            if (p.kind().equals("ADD")) {
                total += p.points();
            } else if (base.containsKey(p.key())) {
                total += (p.kind().equals("EDIT") ? p.points() : 0) - base.get(p.key());
            }
        }
        return new Total(group, total, draft.map(Drafts.Draft::version).orElse(null));
    }

    /** Quản trị tự nhập thì coi như đã duyệt, vẫn hoàn tác được. */
    @Transactional
    long create(Content c) {
        var v = check(c);
        long id = bind(db.sql("""
                INSERT INTO proposal (kind, area_code, skill_key, name, points, ref, quote, source, status)
                VALUES (:kind, :area, :key, :name, :points, :ref, :quote, 'ADMIN', 'APPROVED') RETURNING id"""), v)
                .query(Long.class).single();
        target(id, v.groups());
        return id;
    }

    /** Sửa được mọi trường. Giữ nguyên trạng thái duyệt, bỏ cảnh báo cũ vì nội dung đã đổi. */
    @Transactional
    void update(long id, Content c) {
        open(id);
        var v = check(c);
        bind(db.sql("""
                UPDATE proposal SET kind = :kind, area_code = :area, skill_key = :key, name = :name,
                       points = :points, ref = :ref, quote = :quote, note = '' WHERE id = :id"""), v)
                .param("id", id).update();
        db.sql("DELETE FROM proposal_group WHERE proposal_id = ? AND applied_version_id IS NULL").param(id).update();
        target(id, v.groups());
    }

    // Nhóm đã ban hành đề xuất mà được chọn lại thì đề xuất chờ áp dụng cho nhóm đó lần nữa.
    private void target(long id, List<Long> targets) {
        for (long group : targets) {
            db.sql("""
                    INSERT INTO proposal_group (proposal_id, group_id) VALUES (?, ?)
                    ON CONFLICT (proposal_id, group_id) DO UPDATE SET applied_version_id = NULL""").params(id, group).update();
        }
    }

    @Transactional
    void delete(long id) {
        open(id);
        db.sql("DELETE FROM proposal WHERE id = ?").param(id).update();
    }

    @Transactional
    void decide(long id, String status) {
        open(id);
        db.sql("UPDATE proposal SET status = ? WHERE id = ?").params(status, id).update();
    }

    /**
     * Đưa đề xuất đã duyệt vào bản nháp của một nhóm, hoặc của mọi nhóm khi only trống. Một đề xuất không áp được
     * thì không nhóm nào đổi. Trả về các nhóm đã nhận.
     */
    @Transactional
    List<Long> apply(Long only) {
        var approved = list().stream().filter(p -> p.status().equals("APPROVED")).toList();
        var targets = new LinkedHashSet<Long>();
        approved.forEach(p -> p.targets().stream().filter(t -> t.draft() == null && (only == null || t.group() == only))
                .forEach(t -> targets.add(t.group())));
        if (targets.isEmpty()) {
            throw invalid("Chưa có đề xuất nào được duyệt");
        }
        for (long group : targets) {
            var mine = approved.stream()
                    .filter(p -> p.targets().stream().anyMatch(t -> t.group() == group && t.draft() == null)).toList();
            try {
                apply(group, mine);
            } catch (ResponseStatusException e) {
                var name = groups.list().stream().filter(g -> g.id() == group).findFirst().orElseThrow().name();
                throw new ResponseStatusException(e.getStatusCode(), "Nhóm " + name + ": " + e.getReason());
            }
        }
        return List.copyOf(targets);
    }

    private void apply(long group, List<Proposal> approved) {
        var draft = drafts.open(group);
        var areas = draft.areas().stream()
                .map(a -> new Drafts.DraftArea(a.code(), a.name(), a.icon(), a.group(), new ArrayList<>(a.criteria()))).toList();
        for (var p : approved) {
            if (p.kind().equals("ADD")) {
                items(areas, p.areaCode()).add(new Drafts.Item(null, p.name(), p.points()));
                continue;
            }
            Long origin = current(group, p.key());
            var from = areas.stream().filter(a -> origin != null && a.criteria().stream().anyMatch(i -> origin.equals(i.originId())))
                    .findFirst()
                    .orElseThrow(() -> invalid("Đề xuất số " + p.id() + " trỏ tới tiêu chí không còn trong bản nháp"));
            var list = from.criteria();
            int at = 0;
            while (!origin.equals(list.get(at).originId())) {
                at++;
            }
            if (p.kind().equals("DELETE")) {
                list.remove(at);
            } else if (from.code().equals(p.areaCode())) {
                list.set(at, new Drafts.Item(origin, p.name(), p.points()));
            } else { // chuyển lĩnh vực: điểm vẫn theo tiêu chí
                list.remove(at);
                items(areas, p.areaCode()).add(new Drafts.Item(origin, p.name(), p.points()));
            }
        }
        drafts.save(group, draft.revision(), areas, draft.levels());
        for (var p : approved) {
            db.sql("""
                    UPDATE proposal_group SET applied_version_id =
                           (SELECT id FROM framework_version WHERE published_at IS NULL AND group_id = :group)
                    WHERE proposal_id = :id AND group_id = :group""").param("group", group).param("id", p.id()).update();
        }
    }

    // Tiêu chí đang áp dụng của nhóm mang mã này.
    private Long current(long group, String key) {
        return db.sql("SELECT c.id FROM criterion c JOIN area a ON a.id = c.area_id WHERE c.skill_key = :key AND a.version_id = "
                + currentOf(group)).param("key", key, Types.VARCHAR).query(Long.class).optional().orElse(null);
    }

    private static List<Drafts.Item> items(List<Drafts.DraftArea> areas, String code) {
        return areas.stream().filter(a -> a.code().equals(code)).findFirst()
                .orElseThrow(() -> invalid("Lĩnh vực của một đề xuất không còn trong bản nháp")).criteria();
    }

    // Đề xuất đang nằm trong một bản nháp thì phải bỏ hoặc ban hành bản nháp đó rồi mới sửa được.
    private void open(long id) {
        if (db.sql("SELECT id FROM proposal WHERE id = ? FOR UPDATE").param(id).query(Long.class).optional().isEmpty()
                || db.sql("""
                        SELECT count(*) FROM proposal_group pg JOIN framework_version v ON v.id = pg.applied_version_id
                        WHERE pg.proposal_id = ? AND v.published_at IS NULL""").param(id).query(Integer.class).single() > 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Đề xuất không còn sửa được");
        }
    }

    // Trả về nội dung đã chuẩn hóa theo loại: trường không dùng thì để trống. Mọi nhóm được chọn đều phải áp được.
    private Content check(Content c) {
        boolean add = c.kind().equals("ADD"), delete = c.kind().equals("DELETE");
        if (c.groups() == null || c.groups().isEmpty()) {
            throw invalid("Chọn ít nhất một nhóm");
        }
        if (!delete && (c.name() == null || c.name().isBlank() || c.points() == null)) {
            throw invalid("Nhập tên tiêu chí và điểm");
        }
        var names = new HashMap<Long, String>();
        groups.list().forEach(g -> names.put(g.id(), g.name()));
        var chosen = List.copyOf(new LinkedHashSet<>(c.groups()));
        for (long group : chosen) {
            groups.require(group);
            if (!add && current(group, c.key()) == null) {
                throw invalid("Nhóm " + names.get(group) + " không có tiêu chí này");
            }
            if (!delete && db.sql("SELECT count(*) FROM area WHERE code = :code AND version_id = " + currentOf(group))
                    .param("code", c.areaCode(), Types.VARCHAR).query(Integer.class).single() == 0) {
                throw invalid("Nhóm " + names.get(group) + " không có lĩnh vực này");
            }
        }
        var ref = c.ref() == null ? "" : c.ref().strip();
        var quote = c.quote() == null ? "" : c.quote().strip();
        return delete
                ? new Content(c.kind(), null, c.key(), null, null, ref, quote, chosen)
                : new Content(c.kind(), c.areaCode(), add ? null : c.key(), c.name().strip(), c.points(), ref, quote, chosen);
    }

    private static JdbcClient.StatementSpec bind(JdbcClient.StatementSpec sql, Content c) {
        return sql.param("kind", c.kind()).param("area", c.areaCode(), Types.VARCHAR)
                .param("key", c.key(), Types.VARCHAR).param("name", c.name(), Types.VARCHAR)
                .param("points", c.points(), Types.INTEGER).param("ref", c.ref()).param("quote", c.quote());
    }

    private static ResponseStatusException invalid(String reason) {
        return new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, reason);
    }
}
