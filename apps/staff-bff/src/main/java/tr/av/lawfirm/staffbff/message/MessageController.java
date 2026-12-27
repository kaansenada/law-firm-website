package tr.av.lawfirm.staffbff.message;

import jakarta.validation.Valid;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tr.av.lawfirm.staffbff.common.StaffProblem;

@RestController
@RequestMapping("/api/v1/messages")
public class MessageController {

    private static final Logger log = LoggerFactory.getLogger(MessageController.class);
    private static final Pattern ID = Pattern.compile("[0-9a-fA-F]{24}");

    private final ContactServiceClient service;

    MessageController(ContactServiceClient service) {
        this.service = service;
    }

    @GetMapping
    public MessagePage list(@Valid ListQuery query) {
        return service.list(query.status(), query.page()).toPage();
    }

    @GetMapping("/{id}")
    public Message open(@PathVariable String id) {
        Message message = service.get(checked(id)).toMessage();
        log.info("message.opened id={}", id);
        return message;
    }

    @PutMapping("/{id}/status")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void setStatus(@PathVariable String id, @Valid @RequestBody StatusChange change) {
        service.setStatus(checked(id), change);
        log.info("message.status_changed id={} status={}", id, change.status());
    }

    private String checked(String id) {
        if (!ID.matcher(id).matches()) {
            throw StaffProblem.NOT_FOUND.failure();
        }
        return id;
    }
}
