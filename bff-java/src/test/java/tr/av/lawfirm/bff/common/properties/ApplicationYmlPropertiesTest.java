package tr.av.lawfirm.bff.common.properties;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.web.ErrorProperties;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.ConfigurationPropertySources;
import org.springframework.boot.env.PropertiesPropertySourceLoader;
import org.springframework.boot.env.PropertySourceLoader;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.boot.web.server.autoconfigure.ForwardedHeaderStrategy;
import org.springframework.core.env.EnumerablePropertySource;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tr.av.lawfirm.bff.BffApplication;

// WHY: the error settings equal Boot's defaults, so only binding the yml itself shows a renamed key is still read.
class ApplicationYmlPropertiesTest {

    private static final List<String> METADATA_FILES = List.of(
            "META-INF/spring-configuration-metadata.json",
            "META-INF/additional-spring-configuration-metadata.json");

    private static final List<String> CONFIG_PATTERNS = List.of(
            "classpath*:application*.yml",
            "classpath*:application*.yaml",
            "classpath*:application*.properties");

    private static final Set<String> BASE_CONFIG_FILES = Set.of(
            "application.yml", "application.yaml", "application.properties");

    private static final List<PropertySourceLoader> LOADERS = List.of(
            new YamlPropertySourceLoader(), new PropertiesPropertySourceLoader());

    private static Map<String, List<EnumerablePropertySource<?>>> documentsByFile;
    private static Binder binder;

    @BeforeAll
    static void loadConfigFiles() throws IOException, URISyntaxException {
        documentsByFile = loadOwnConfigFiles();
        assertThat(documentsByFile)
                .as("no application*.yml/.yaml/.properties found in the BFF's own resources")
                .isNotEmpty()
                .containsKey("application.yml");
        List<PropertySource<?>> baseDocuments = documentsByFile.entrySet().stream()
                .filter(file -> BASE_CONFIG_FILES.contains(file.getKey()))
                .flatMap(file -> file.getValue().stream())
                .collect(Collectors.toList());
        binder = new Binder(ConfigurationPropertySources.from(baseDocuments));
    }

    @Test
    void errorResponseSettingsAreBoundFromTheCurrentPrefix() {
        ErrorProperties error = binder.bind("spring.web.error", ErrorProperties.class)
                .orElseThrow(() -> new AssertionError("spring.web.error is not set in application.yml"));

        assertThat(error.getIncludeStacktrace()).isEqualTo(ErrorProperties.IncludeAttribute.NEVER);
        assertThat(error.getIncludeMessage()).isEqualTo(ErrorProperties.IncludeAttribute.NEVER);
        assertThat(error.isIncludeException()).isFalse();
        assertThat(error.getIncludeBindingErrors()).isEqualTo(ErrorProperties.IncludeAttribute.NEVER);
        assertThat(binder.bind("server.error", ErrorProperties.class).isBound())
                .as("server.error.* is no longer read by Boot 4").isFalse();
    }

    @Test
    void forwardedHeadersAreResolvedByTheWebServer() {
        assertThat(binder.bind("server.request.header.forwarded.strategy", ForwardedHeaderStrategy.class).get())
                .isEqualTo(ForwardedHeaderStrategy.WEB_SERVER);
    }

    @Test
    void everyKeyIsKnownAndNotDeprecated() throws IOException {
        JsonMetadata metadata = loadMetadata();
        List<String> problems = new ArrayList<>();
        documentsByFile.forEach((file, documents) -> {
            for (int index = 0; index < documents.size(); index++) {
                String where = file + " (document " + (index + 1) + ")";
                for (String key : new TreeSet<>(List.of(documents.get(index).getPropertyNames()))) {
                    checkKey(metadata, key).ifPresent(problem -> problems.add(where + ": " + problem));
                }
            }
        });
        assertThat(problems).isEmpty();
    }

    private static Optional<String> checkKey(JsonMetadata metadata, String key) {
        String name = key.contains("[") ? key.substring(0, key.indexOf('[')) : key;
        JsonNode property = metadata.properties().get(name);
        String mapName = name;
        String mapKey = key.contains("[") ? key.substring(key.indexOf('[') + 1, key.indexOf(']')) : null;
        if (property == null) {
            int dot = enclosingMapDot(metadata.properties(), name);
            if (dot < 0) {
                return Optional.of(key + " is unknown");
            }
            mapName = name.substring(0, dot);
            property = metadata.properties().get(mapName);
            String rest = name.substring(dot + 1);
            mapKey = rest.contains(".") ? rest.substring(0, rest.indexOf('.')) : rest;
        }
        if (property.path("deprecated").asBoolean(false) || property.has("deprecation")) {
            return Optional.of(key + " is deprecated, use "
                    + property.path("deprecation").path("replacement").asString(""));
        }
        if (mapKey != null && isMap(property)) {
            Optional<Set<String>> allowed = allowedMapKeys(metadata, mapName, property);
            if (allowed.isPresent() && !allowed.get().contains(relaxed(mapKey))) {
                return Optional.of(key + ": '" + mapKey + "' is not a known key of " + mapName);
            }
        }
        return Optional.empty();
    }

    private static int enclosingMapDot(Map<String, JsonNode> properties, String name) {
        for (int dot = name.lastIndexOf('.'); dot > 0; dot = name.lastIndexOf('.', dot - 1)) {
            JsonNode candidate = properties.get(name.substring(0, dot));
            if (candidate != null && isMap(candidate)) {
                return dot;
            }
        }
        return -1;
    }

    private static boolean isMap(JsonNode property) {
        return property.path("type").asString("").startsWith("java.util.Map");
    }

    private static Optional<Set<String>> allowedMapKeys(JsonMetadata metadata, String mapName, JsonNode property) {
        JsonNode keyHint = metadata.hints().get(mapName + ".keys");
        // WHY: a hint with a provider (e.g. logger-name) lists examples, not every allowed key.
        if (keyHint != null && keyHint.path("values").size() > 0 && keyHint.path("providers").isEmpty()) {
            return Optional.of(StreamSupport.stream(keyHint.path("values").spliterator(), false)
                    .map(value -> relaxed(value.path("value").asString()))
                    .collect(Collectors.toSet()));
        }
        // WHY: Boot ships no key hints for enum-keyed maps such as spring.jackson.deserialization; the enum is the hint.
        return enumKeyConstants(property.path("type").asString(""));
    }

    private static Optional<Set<String>> enumKeyConstants(String mapType) {
        int open = mapType.indexOf('<');
        int comma = mapType.indexOf(',', open);
        if (open < 0 || comma < 0) {
            return Optional.empty();
        }
        try {
            Class<?> keyType = Class.forName(mapType.substring(open + 1, comma).trim(), false,
                    ApplicationYmlPropertiesTest.class.getClassLoader());
            if (!keyType.isEnum()) {
                return Optional.empty();
            }
            return Optional.of(Arrays.stream(keyType.getEnumConstants())
                    .map(constant -> relaxed(((Enum<?>) constant).name()))
                    .collect(Collectors.toSet()));
        } catch (ClassNotFoundException notOnClasspath) {
            return Optional.empty();
        }
    }

    private static String relaxed(String key) {
        return key.replace("-", "").replace("_", "").toLowerCase(Locale.ROOT);
    }

    private static Map<String, List<EnumerablePropertySource<?>>> loadOwnConfigFiles()
            throws IOException, URISyntaxException {
        Path ownResources = Path.of(BffApplication.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
        Map<String, List<EnumerablePropertySource<?>>> byFile = new LinkedHashMap<>();
        for (String pattern : CONFIG_PATTERNS) {
            for (Resource resource : resolver.getResources(pattern)) {
                if (!"file".equals(resource.getURL().getProtocol())
                        || !Path.of(resource.getURI()).startsWith(ownResources)) {
                    continue;
                }
                String file = resource.getFilename();
                List<EnumerablePropertySource<?>> documents = new ArrayList<>();
                for (PropertySource<?> document : loaderFor(file).load(file, resource)) {
                    documents.add((EnumerablePropertySource<?>) document);
                }
                assertThat(documents).as(file + " has no documents").isNotEmpty();
                byFile.put(file, documents);
            }
        }
        return byFile;
    }

    private static PropertySourceLoader loaderFor(String file) {
        return LOADERS.stream()
                .filter(loader -> Arrays.stream(loader.getFileExtensions()).anyMatch(file::endsWith))
                .findFirst()
                .orElseThrow(() -> new AssertionError("no loader for " + file));
    }

    private static JsonMetadata loadMetadata() throws IOException {
        JsonMapper json = JsonMapper.builder().build();
        Map<String, JsonNode> properties = new HashMap<>();
        Map<String, JsonNode> hints = new HashMap<>();
        ClassLoader loader = ApplicationYmlPropertiesTest.class.getClassLoader();
        for (String file : METADATA_FILES) {
            for (URL url : Collections.list(loader.getResources(file))) {
                try (InputStream in = url.openStream()) {
                    JsonNode root = json.readTree(in);
                    for (JsonNode property : root.path("properties")) {
                        properties.merge(property.path("name").asString(), property,
                                (known, extra) -> extra.has("deprecation") ? extra : known);
                    }
                    for (JsonNode hint : root.path("hints")) {
                        hints.putIfAbsent(hint.path("name").asString(), hint);
                    }
                }
            }
        }
        assertThat(properties).as("Boot metadata on the test classpath").containsKey("server.port");
        return new JsonMetadata(properties, hints);
    }

    private record JsonMetadata(Map<String, JsonNode> properties, Map<String, JsonNode> hints) {
    }
}
