package tr.av.lawfirm.publicbff;

import com.atlassian.oai.validator.model.Request;
import com.atlassian.oai.validator.model.SimpleRequest;
import java.io.UnsupportedEncodingException;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import tr.av.lawfirm.websupport.ContractValidator;

public final class OpenApiContract {

    private static final ContractValidator CONTRACT = new ContractValidator("public-bff.yaml");

    private OpenApiContract() {
    }

    public static void assertGetMatches(String path, MockHttpServletResponse response) throws UnsupportedEncodingException {
        CONTRACT.assertResponseMatches(path, Request.Method.GET, response);
    }

    public static void assertPostMatches(String path, String requestBody, MockHttpServletResponse response)
            throws UnsupportedEncodingException {
        CONTRACT.assertMatches(SimpleRequest.Builder.post(path)
                .withContentType(MediaType.APPLICATION_JSON_VALUE)
                .withBody(requestBody)
                .build(), response);
    }

    public static void assertPostResponseMatches(String path, MockHttpServletResponse response)
            throws UnsupportedEncodingException {
        CONTRACT.assertResponseMatches(path, Request.Method.POST, response);
    }
}
