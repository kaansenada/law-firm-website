package tr.av.lawfirm.publicbff.reviews;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ReviewsController {

    static final String PATH = "/api/v1/reviews";

    private final ReviewsService service;

    public ReviewsController(ReviewsService service) {
        this.service = service;
    }

    @GetMapping(PATH)
    public ReviewsResponse get() {
        return service.reviews();
    }
}
