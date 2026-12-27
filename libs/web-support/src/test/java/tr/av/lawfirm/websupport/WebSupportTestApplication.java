package tr.av.lawfirm.websupport;

import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;

// WHY: a library has no application class, and the web slice tests need one to start from.
@SpringBootApplication
@Import(ApiExceptionHandler.class)
class WebSupportTestApplication {
}
