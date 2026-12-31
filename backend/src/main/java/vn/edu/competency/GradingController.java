package vn.edu.competency;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.security.Principal;
import java.time.LocalDate;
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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** Quản trị chấm và giao việc (/api/admin/**); chuyên viên chỉ nộp link minh chứng cho việc của mình. */
@RestController
class GradingController {

    record ScoreIn(Integer points) {} // null: chưa đánh giá
    record TaskIn(@NotNull Long criterionId, @NotBlank @Size(max = 500) String description, @NotNull Integer points, LocalDate dueDate) {}
    record EvidenceIn(@NotBlank @Size(max = 2000) String url) {}
    record ApproveIn(String evidenceUrl) {}
    record ReturnIn(String evidenceUrl, @NotBlank @Size(max = 500) String note) {}

    private final Grading grading;
    private final Users users;

    GradingController(Grading grading, Users users) {
        this.grading = grading;
        this.users = users;
    }

    @GetMapping("/api/admin/evidence")
    List<Grading.Waiting> queue() {
        return grading.queue();
    }

    @PutMapping("/api/admin/staff/{id}/scores/{criterionId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void score(@PathVariable long id, @PathVariable long criterionId, @RequestBody ScoreIn in, Principal principal) {
        grading.score(id, criterionId, in.points(), me(principal));
    }

    @PostMapping("/api/admin/staff/{id}/tasks")
    @ResponseStatus(HttpStatus.CREATED)
    void assign(@PathVariable long id, @Valid @RequestBody TaskIn in, Principal principal) {
        grading.assign(id, in.criterionId(), in.description().strip(), in.points(), in.dueDate(), me(principal));
    }

    @DeleteMapping("/api/admin/tasks/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void cancel(@PathVariable long id) {
        grading.cancel(id);
    }

    @PostMapping("/api/admin/tasks/{id}/approve")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void approve(@PathVariable long id, @RequestBody ApproveIn in, Principal principal) {
        grading.approve(id, in.evidenceUrl(), me(principal));
    }

    @PostMapping("/api/admin/tasks/{id}/return")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void sendBack(@PathVariable long id, @Valid @RequestBody ReturnIn in, Principal principal) {
        grading.sendBack(id, in.evidenceUrl(), in.note().strip(), me(principal));
    }

    @PutMapping("/api/tasks/{id}/evidence")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void submit(@PathVariable long id, @Valid @RequestBody EvidenceIn in, Principal principal) {
        grading.submit(me(principal), id, in.url());
    }

    /** Gửi kèm lý do để màn hình nói được vì sao không làm được. */
    @ExceptionHandler(ResponseStatusException.class)
    ResponseEntity<Map<String, String>> reason(ResponseStatusException e) {
        return ResponseEntity.status(e.getStatusCode()).body(Map.of("message", String.valueOf(e.getReason())));
    }

    // Người gọi luôn lấy từ phiên đăng nhập, không lấy từ yêu cầu.
    private long me(Principal principal) {
        return users.find(principal.getName())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED)).id();
    }
}
