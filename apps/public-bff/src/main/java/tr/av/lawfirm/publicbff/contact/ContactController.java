package tr.av.lawfirm.publicbff.contact;

import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ContactController {

    private final ContactService service;

    public ContactController(ContactService service) {
        this.service = service;
    }

    @PostMapping(path = ContactWebConfig.PATH, consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ContactAccepted> create(@Valid @RequestBody ContactRequest request) {
        service.submit(request);
        return ResponseEntity.accepted().contentType(MediaType.APPLICATION_JSON).body(ContactAccepted.RECEIVED);
    }
}
