package tr.av.lawfirm.publicbff.contact;

import java.util.function.Predicate;
import org.springframework.mail.MailSendException;
import tr.av.lawfirm.websupport.ExceptionTypes;

final class MailFailures {

    private MailFailures() {
    }

    static String types(Throwable exception) {
        return ExceptionTypes.chain(exception, MailFailures::reasonBehind);
    }

    static boolean anyMatches(Throwable exception, Predicate<Throwable> condition) {
        return ExceptionTypes.contains(exception, MailFailures::reasonBehind, condition);
    }

    private static Throwable reasonBehind(Throwable exception) {
        // WHY: when the server rejects one mail, or stalls during the send, Spring keeps the reason here and leaves the cause empty.
        if (exception instanceof MailSendException mail && mail.getCause() == null
                && mail.getMessageExceptions().length > 0) {
            return mail.getMessageExceptions()[0];
        }
        return exception.getCause();
    }
}
