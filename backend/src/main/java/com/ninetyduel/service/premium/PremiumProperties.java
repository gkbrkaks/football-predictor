package com.ninetyduel.service.premium;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "premium")
public class PremiumProperties {

    private FreeLimits freeLimits = new FreeLimits();
    private PremiumLimits premiumLimits = new PremiumLimits();
    /** Public leagues with no other member for this many days are left out of the public list. */
    private int hideLonelyPublicLeaguesAfterDays = 30;
    /** Free users over the limit can pick another active league at most this often. */
    private int activeLeagueChangeDays = 30;
    /** Free plan: after leaving a league, no new league of that type for this many days. */
    private int leaveJoinCooldownDays = 7;
    private Apple apple = new Apple();
    private Google google = new Google();

    @Getter
    @Setter
    public static class FreeLimits {
        /** Private leagues (created or joined) a free user may be in. */
        private int privateLeagues = 1;
        /** Public leagues (created or joined) a free user may be in. */
        private int publicLeagues = 1;
    }

    /** High caps for premium (keeps the public list clean and stops mass league creation). */
    @Getter
    @Setter
    public static class PremiumLimits {
        private int privateLeagues = 10;
        private int publicLeagues = 10;
        /** Public leagues a premium user may own (created by them). */
        private int ownedPublicLeagues = 10;
    }

    @Getter
    @Setter
    public static class Apple {
        private String bundleId = "";
        /** App Store Connect "Apple ID" of the app (required to verify production data). */
        private Long appAppleId;
        /** App Store Connect API key (Users and Access → Integrations → In-App Purchase). */
        private String issuerId = "";
        private String keyId = "";
        /** Contents of the .p8 key (PEM). Alternatively {@link #privateKeyPath}. */
        private String privateKey = "";
        private String privateKeyPath = "";
        /** Folder with Apple root certificates (AppleRootCA-G3.cer, AppleRootCA-G2.cer, AppleIncRootCertificate.cer). */
        private String rootCertificatesDir = "";
        /** AUTO (production, then sandbox), PRODUCTION or SANDBOX. */
        private String environment = "AUTO";
        private List<String> productIds = new ArrayList<>();
    }

    @Getter
    @Setter
    public static class Google {
        private String packageName = "";
        /** Service account JSON (content). Alternatively {@link #serviceAccountPath}. */
        private String serviceAccountJson = "";
        private String serviceAccountPath = "";
        /** Shared secret expected as ?token= on the Pub/Sub push endpoint. */
        private String rtdnToken = "";
        private List<String> productIds = new ArrayList<>();
    }
}
