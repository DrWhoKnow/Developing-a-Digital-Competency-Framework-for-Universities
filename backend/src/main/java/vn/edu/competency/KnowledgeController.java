package vn.edu.competency;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** Chỉ ADMIN, chặn ở SecurityConfig (/api/admin/**). */
@RestController
@RequestMapping("/api/admin/knowledge")
class KnowledgeController {

    record NoteIn(@NotNull @Size(max = 1000) String description, @NotNull @Size(max = 1000) String guidance) {}
    record FaqIn(@NotBlank @Size(max = 200) String question, @NotBlank @Size(max = 2000) String answer) {}

    private final Knowledge knowledge;

    KnowledgeController(Knowledge knowledge) {
        this.knowledge = knowledge;
    }

    @GetMapping
    Knowledge.Content content() {
        return knowledge.content();
    }

    @PutMapping("/criteria/{key}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void saveNote(@PathVariable String key, @Valid @RequestBody NoteIn in) {
        knowledge.saveNote(key, in.description(), in.guidance());
    }

    @PostMapping("/faqs")
    @ResponseStatus(HttpStatus.CREATED)
    Map<String, Long> addFaq(@Valid @RequestBody FaqIn in) {
        return Map.of("id", knowledge.addFaq(in.question(), in.answer()));
    }

    @PutMapping("/faqs/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void updateFaq(@PathVariable long id, @Valid @RequestBody FaqIn in) {
        knowledge.updateFaq(id, in.question(), in.answer());
    }

    @DeleteMapping("/faqs/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteFaq(@PathVariable long id) {
        knowledge.deleteFaq(id);
    }

    /** Gửi kèm lý do để màn hình nói được vì sao không làm được. */
    @ExceptionHandler(ResponseStatusException.class)
    ResponseEntity<Map<String, String>> reason(ResponseStatusException e) {
        return ResponseEntity.status(e.getStatusCode()).body(Map.of("message", String.valueOf(e.getReason())));
    }
}
