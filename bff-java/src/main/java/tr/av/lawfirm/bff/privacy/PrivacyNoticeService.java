package tr.av.lawfirm.bff.privacy;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Service;
import tr.av.lawfirm.bff.common.properties.PrivacyProperties;

// WHY: a missing active notice is a server misconfiguration, not a visitor error, so it fails with a 500 instead of a 409.
@Service
@EnableConfigurationProperties(PrivacyProperties.class)
public class PrivacyNoticeService {

    private static final Logger log = LoggerFactory.getLogger(PrivacyNoticeService.class);

    private final PrivacyNoticeRepository repository;
    private final String currentVersion;
    private volatile boolean currentConfirmed;

    public PrivacyNoticeService(PrivacyNoticeRepository repository, PrivacyProperties properties) {
        this.repository = repository;
        this.currentVersion = properties.currentNoticeVersion();
    }

    public String currentVersion() {
        return currentVersion;
    }

    public boolean isCurrent(String version) {
        if (!currentVersion.equals(version)) {
            return false;
        }
        ensureCurrentNoticeIsActive();
        return true;
    }

    private void ensureCurrentNoticeIsActive() {
        if (currentConfirmed) {
            return;
        }
        if (!repository.existsByIdAndActiveTrue(currentVersion)) {
            log.error("privacy_notice.not_active version={}", currentVersion);
            throw new IllegalStateException("The configured privacy notice is not active in privacy_notices");
        }
        currentConfirmed = true;
    }
}
