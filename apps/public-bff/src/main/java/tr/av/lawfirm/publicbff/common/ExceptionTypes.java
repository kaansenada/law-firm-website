package tr.av.lawfirm.publicbff.common;

import java.util.Objects;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.mail.MailSendException;

// WHY: exception messages can quote personal data, so logs get class names only; the causes tell a refused connection from a wrong password.
public final class ExceptionTypes {

    // WHY: a cause chain can loop back on itself.
    private static final int MAX_DEPTH = 10;

    private ExceptionTypes() {
    }

    public static String chain(Throwable exception) {
        return links(exception)
                .map(link -> link.getClass().getName())
                .collect(Collectors.joining("<-"));
    }

    public static boolean contains(Throwable exception, Predicate<Throwable> condition) {
        return links(exception).anyMatch(condition);
    }

    private static Stream<Throwable> links(Throwable exception) {
        return Stream.iterate(exception, Objects::nonNull, ExceptionTypes::causeOf).limit(MAX_DEPTH);
    }

    private static Throwable causeOf(Throwable exception) {
        // WHY: when the server rejects one mail, or stalls during the send, Spring keeps the reason here and leaves the cause empty.
        if (exception instanceof MailSendException mail && mail.getCause() == null
                && mail.getMessageExceptions().length > 0) {
            return mail.getMessageExceptions()[0];
        }
        return exception.getCause();
    }
}
