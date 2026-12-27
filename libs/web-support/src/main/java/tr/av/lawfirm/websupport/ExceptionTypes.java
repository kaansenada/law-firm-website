package tr.av.lawfirm.websupport;

import java.util.Objects;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;
import java.util.stream.Stream;

// WHY: exception messages can quote personal data, so logs get class names only; the causes tell a refused connection from a wrong password.
public final class ExceptionTypes {

    // WHY: a cause chain can loop back on itself.
    private static final int MAX_DEPTH = 10;

    private ExceptionTypes() {
    }

    public static String chain(Throwable exception) {
        return chain(exception, Throwable::getCause);
    }

    // WHY: some libraries keep the reason outside getCause, so the caller can say where to look.
    public static String chain(Throwable exception, UnaryOperator<Throwable> causeOf) {
        return links(exception, causeOf)
                .map(link -> link.getClass().getName())
                .collect(Collectors.joining("<-"));
    }

    public static boolean contains(Throwable exception, UnaryOperator<Throwable> causeOf,
            Predicate<Throwable> condition) {
        return links(exception, causeOf).anyMatch(condition);
    }

    private static Stream<Throwable> links(Throwable exception, UnaryOperator<Throwable> causeOf) {
        return Stream.iterate(exception, Objects::nonNull, causeOf).limit(MAX_DEPTH);
    }
}
