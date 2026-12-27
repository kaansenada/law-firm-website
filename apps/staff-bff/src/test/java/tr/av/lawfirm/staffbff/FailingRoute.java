package tr.av.lawfirm.staffbff;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

// WHY: the generic 500 needs a handler that fails, behind the real security chain.
@RestController
class FailingRoute {

    @GetMapping("/api/v1/test-failure")
    void fail() {
        throw new IllegalStateException("test only");
    }
}
