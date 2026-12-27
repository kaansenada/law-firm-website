package tr.av.lawfirm.contactservice.privacy;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Service;
import tr.av.lawfirm.contactservice.common.properties.PrivacyProperties;

@Service
@EnableConfigurationProperties(PrivacyProperties.class)
public class PrivacyNoticeService {

    private final String currentVersion;

    public PrivacyNoticeService(PrivacyProperties properties) {
        this.currentVersion = properties.currentNoticeVersion();
    }

    public String currentVersion() {
        return currentVersion;
    }

    public boolean isCurrent(String version) {
        return currentVersion.equals(version);
    }
}
