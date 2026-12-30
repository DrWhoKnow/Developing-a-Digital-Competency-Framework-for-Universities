package vn.edu.competency;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** Mọi đường dẫn /api/admin/** chỉ dành cho ADMIN, chặn ở SecurityConfig. */
@RestController
@RequestMapping("/api/admin")
class AdminController {

    record Versions(List<FrameworkQueries.Version> published, Drafts.Draft draft) {} // draft null: chưa có bản nháp
    record ItemIn(Long originId, @NotBlank @Size(max = 200) String name, @Min(1) @Max(100) int maxPoints) {}
    // code trống: lĩnh vực mới. icon và group chỉ nhận giá trị màn hình vẽ được.
    record AreaIn(String code, @NotBlank @Size(max = 100) String name,
                  @NotNull @Pattern(regexp = "[a-z0-9-]{1,40}") String icon,
                  @NotNull @Pattern(regexp = "base|create|apply") String group,
                  @NotNull @Size(max = 50) List<@Valid @NotNull ItemIn> criteria) {}
    record LevelIn(@NotBlank @Size(max = 50) String name, @Min(0) @Max(100) int minPoints) {}
    record DraftIn(int revision, @NotNull @Size(max = 20) List<@Valid @NotNull AreaIn> areas,
                   @NotNull @Size(min = 1, max = 8) List<@Valid @NotNull LevelIn> levels) {}

    private final Drafts drafts;
    private final FrameworkQueries framework;

    private final Reports reports;
    private final Groups groups;

    record GroupIn(@NotBlank @Size(max = 100) String name, Long copyFrom) {}

    AdminController(Drafts drafts, FrameworkQueries framework, Reports reports, Groups groups) {
        this.groups = groups;
        this.reports = reports;
        this.drafts = drafts;
        this.framework = framework;
    }

    @GetMapping("/overview")
    Reports.Dashboard overview(@RequestParam(defaultValue = "1") long group) {
        return reports.dashboard(groups.require(group));
    }

    @GetMapping("/staff/{id}")
    Reports.Person staff(@PathVariable long id) {
        return reports.person(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    @GetMapping("/versions")
    Versions versions(@RequestParam(defaultValue = "1") long group) {
        return new Versions(framework.publishedVersions(groups.require(group)), drafts.find(group).orElse(null));
    }

    @GetMapping("/versions/{id}")
    FrameworkQueries.Framework version(@PathVariable long id) {
        return framework.published(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    @PostMapping("/draft")
    Drafts.Draft open(@RequestParam(defaultValue = "1") long group) {
        return drafts.open(groups.require(group));
    }

    @PutMapping("/draft")
    Drafts.Draft save(@RequestParam(defaultValue = "1") long group, @Valid @RequestBody DraftIn in) {
        return drafts.save(groups.require(group), in.revision(),
                in.areas().stream().map(a -> new Drafts.DraftArea(a.code(), a.name(), a.icon(), a.group(), a.criteria().stream()
                        .map(c -> new Drafts.Item(c.originId(), c.name(), c.maxPoints())).toList())).toList(),
                in.levels().stream().map(l -> new FrameworkQueries.Level(l.name(), l.minPoints())).toList());
    }

    @DeleteMapping("/draft")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void discard(@RequestParam(defaultValue = "1") long group, @RequestParam int revision) {
        drafts.discard(groups.require(group), revision);
    }

    @GetMapping("/draft/review")
    Drafts.Review review(@RequestParam(defaultValue = "1") long group) {
        return drafts.review(groups.require(group));
    }

    /** revision là bản mà quản trị đã xem trong hộp xác nhận; bản nháp đổi sau đó thì trả 409. */
    @PostMapping("/draft/publish")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void publish(@RequestParam(defaultValue = "1") long group, @RequestParam int revision) {
        drafts.publish(groups.require(group), revision);
    }

    @PostMapping("/groups")
    @ResponseStatus(HttpStatus.CREATED)
    Map<String, Long> addGroup(@Valid @RequestBody GroupIn in) {
        return Map.of("id", groups.create(in.name(), in.copyFrom()));
    }

    @PutMapping("/groups/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void renameGroup(@PathVariable long id, @Valid @RequestBody GroupIn in) {
        groups.rename(id, in.name());
    }

    @DeleteMapping("/groups/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void hideGroup(@PathVariable long id) {
        groups.hide(id);
    }

    @PutMapping("/staff/{id}/group")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void moveStaff(@PathVariable long id, @RequestParam long group) {
        groups.move(id, group);
    }

    /** Gửi kèm lý do để màn hình nói được vì sao không làm được. */
    @ExceptionHandler(ResponseStatusException.class)
    ResponseEntity<Map<String, String>> reason(ResponseStatusException e) {
        return ResponseEntity.status(e.getStatusCode()).body(Map.of("message", String.valueOf(e.getReason())));
    }
}
