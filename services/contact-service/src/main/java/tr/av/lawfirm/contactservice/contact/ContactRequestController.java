package tr.av.lawfirm.contactservice.contact;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import tr.av.lawfirm.contactservice.security.AllowedCaller;
import tr.av.lawfirm.contactservice.security.Caller;

@RestController
public class ContactRequestController {

    static final String PATH = "/contact-requests";

    private final ContactRequestService service;

    public ContactRequestController(ContactRequestService service) {
        this.service = service;
    }

    @PostMapping(path = PATH, consumes = MediaType.APPLICATION_JSON_VALUE)
    @AllowedCaller(Caller.PUBLIC_BFF)
    public ResponseEntity<ContactRequestCreated> create(@Valid @RequestBody NewContactRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(new ContactRequestCreated(service.store(request)));
    }

    @GetMapping(PATH)
    @AllowedCaller(Caller.STAFF_BFF)
    public ContactRequestPage list(@RequestParam ContactRequestDocument.Status status,
            @RequestParam(defaultValue = "1") @Min(1) @Max(100_000) int page) {
        return service.page(status, page);
    }

    @GetMapping(PATH + "/{id}")
    @AllowedCaller(Caller.STAFF_BFF)
    public ContactRequestDetail get(@PathVariable String id) {
        return service.find(id).orElseThrow(ContactRequestController::notFound);
    }

    @PutMapping(path = PATH + "/{id}/status", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @AllowedCaller(Caller.STAFF_BFF)
    public void setStatus(@PathVariable String id, @Valid @RequestBody StatusChange change) {
        if (!service.setStatus(id, change.toStatus())) {
            throw notFound();
        }
    }

    private static ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND);
    }
}
