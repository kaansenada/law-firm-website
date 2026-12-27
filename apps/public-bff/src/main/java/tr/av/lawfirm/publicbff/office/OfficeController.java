package tr.av.lawfirm.publicbff.office;

import java.time.Duration;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class OfficeController {

    static final String PATH = "/api/v1/office";

    // WHY: short, so a config change shows up within the hour.
    static final CacheControl CACHE = CacheControl.maxAge(Duration.ofHours(1)).cachePublic();

    private final OfficeService service;

    public OfficeController(OfficeService service) {
        this.service = service;
    }

    @GetMapping(PATH)
    public ResponseEntity<Office> get() {
        return ResponseEntity.ok().cacheControl(CACHE).body(service.office());
    }
}
