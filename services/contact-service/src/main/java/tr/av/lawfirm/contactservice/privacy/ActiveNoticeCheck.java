package tr.av.lawfirm.contactservice.privacy;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.stereotype.Component;

// WHY: refuse to start instead of creating the record: which notice visitors read is a legal fact the service must not invent.
// WHY: InitializingBean, not SmartLifecycle, so the check runs during refresh, before the web server accepts traffic.
@Component
public class ActiveNoticeCheck implements InitializingBean {

    private static final Logger log = LoggerFactory.getLogger(ActiveNoticeCheck.class);

    // WHY: a relative script path, because Git Bash on Windows rewrites an absolute one.
    static final String ACTIVATE_COMMAND = "docker compose -f infra/compose/compose.yaml exec mongo "
            + "mongosh --quiet docker-entrypoint-initdb.d/init.js";

    private final PrivacyNoticeRepository repository;
    private final String currentVersion;

    public ActiveNoticeCheck(PrivacyNoticeRepository repository, PrivacyNoticeService notices) {
        this.repository = repository;
        this.currentVersion = notices.currentVersion();
    }

    @Override
    public void afterPropertiesSet() {
        if (!repository.existsByIdAndActiveTrue(currentVersion)) {
            throw new IllegalStateException("Privacy notice " + currentVersion
                    + " (PRIVACY_NOTICE_CURRENT_VERSION) is not active in privacy_notices. Set the version in"
                    + " infra/compose/.env, recreate MongoDB with"
                    + " `docker compose -f infra/compose/compose.yaml up -d --wait mongo`,"
                    + " then run from the repo root: `" + ACTIVATE_COMMAND + "`");
        }
        log.info("privacy_notice.active version={}", currentVersion);
    }
}
