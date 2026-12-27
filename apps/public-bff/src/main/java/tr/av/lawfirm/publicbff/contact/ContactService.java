package tr.av.lawfirm.publicbff.contact;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class ContactService {

    private static final Logger log = LoggerFactory.getLogger(ContactService.class);

    private final ContactServiceClient contactService;

    public ContactService(ContactServiceClient contactService) {
        this.contactService = contactService;
    }

    public void submit(ContactRequest request) {
        if (request.honeypotFilled()) {
            log.info("contact_request.honeypot_triggered");
            return;
        }
        contactService.submit(request);
        log.info("contact_request.forwarded");
    }
}
