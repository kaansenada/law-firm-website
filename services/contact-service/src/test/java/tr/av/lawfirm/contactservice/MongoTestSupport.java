package tr.av.lawfirm.contactservice;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Path;
import org.testcontainers.containers.Container.ExecResult;
import org.testcontainers.mongodb.MongoDBContainer;
import org.testcontainers.utility.DockerImageName;
import org.testcontainers.utility.MountableFile;

public final class MongoTestSupport {

    public static final String DATABASE = "lawfirm";

    private static final Path INIT_JS = Path.of("..", "..", "infra", "compose", "mongo-init", "init.js");

    private MongoTestSupport() {
    }

    public static MongoDBContainer newContainer() {
        return new MongoDBContainer(DockerImageName.parse("mongo:8.0"))
                .withCopyFileToContainer(MountableFile.forHostPath(INIT_JS), "/init/init.js");
    }

    public static void initialize(MongoDBContainer mongo, String noticeVersion, int retentionDays)
            throws IOException, InterruptedException {
        ExecResult result = runInitScript(mongo, "PRIVACY_NOTICE_CURRENT_VERSION=" + noticeVersion,
                "CONTACT_RETENTION_DAYS=" + retentionDays);
        assertThat(result.getExitCode()).as(result.getStderr()).isZero();
    }

    static ExecResult runInitScript(MongoDBContainer mongo, String firstVariable, String secondVariable)
            throws IOException, InterruptedException {
        return mongo.execInContainer("env", firstVariable, secondVariable, "mongosh", "--quiet", "/init/init.js");
    }
}
