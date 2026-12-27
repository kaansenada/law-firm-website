package tr.av.lawfirm.staffbff.security;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;
import tr.av.lawfirm.staffbff.common.StaffProblem;

// WHY: the security filters answer before Spring MVC, so the shared error handler never sees these requests.
@Component
class ProblemWriter {

    private record Body(String title, int status, String detail) {
    }

    private final JsonMapper json;

    ProblemWriter(JsonMapper json) {
        this.json = json;
    }

    void write(HttpServletResponse response, StaffProblem problem) throws IOException {
        ProblemDetail body = problem.body();
        response.setStatus(body.getStatus());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.getOutputStream().write(
                json.writeValueAsBytes(new Body(body.getTitle(), body.getStatus(), body.getDetail())));
    }
}
