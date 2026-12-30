package vn.edu.competency;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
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

/** Chỉ ADMIN, chặn ở SecurityConfig (/api/admin/**). */
@RestController
@RequestMapping("/api/admin/proposals")
class ProposalController {

    record ContentIn(@NotNull @Pattern(regexp = "ADD|EDIT|DELETE") String kind, String areaCode, String key,
                     @Size(max = 200) String name, @Min(1) @Max(100) Integer points,
                     @Size(max = 200) String ref, @Size(max = 2000) String quote,
                     @Size(max = 100) List<@NotNull Long> groups) {
        Proposals.Content content() {
            return new Proposals.Content(kind, areaCode, key, name, points, ref, quote, groups);
        }
    }
    record StatusIn(@NotNull @Pattern(regexp = "WAITING|APPROVED|REJECTED") String status) {}

    private final Proposals proposals;
    ProposalController(Proposals proposals) {
        this.proposals = proposals;
    }

    @GetMapping
    Proposals.Board board() {
        return proposals.board();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    Map<String, Long> create(@Valid @RequestBody ContentIn in) {
        return Map.of("id", proposals.create(in.content()));
    }

    @PutMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void update(@PathVariable long id, @Valid @RequestBody ContentIn in) {
        proposals.update(id, in.content());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable long id) {
        proposals.delete(id);
    }

    @PostMapping("/{id}/status")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void decide(@PathVariable long id, @Valid @RequestBody StatusIn in) {
        proposals.decide(id, in.status());
    }

    @PostMapping("/apply")
    Map<String, List<Long>> apply(@RequestParam(required = false) Long group) {
        return Map.of("groups", proposals.apply(group));
    }

    /** Gửi kèm lý do để màn hình nói được vì sao không làm được. */
    @ExceptionHandler(ResponseStatusException.class)
    ResponseEntity<Map<String, String>> reason(ResponseStatusException e) {
        return ResponseEntity.status(e.getStatusCode()).body(Map.of("message", String.valueOf(e.getReason())));
    }
}
