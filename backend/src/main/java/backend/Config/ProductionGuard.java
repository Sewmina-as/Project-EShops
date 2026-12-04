package backend.config;

import org.springframework.beans.factory.InitializingBean;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Refuses to start the {@code prod} profile with settings that are only acceptable in development: built-in dev
 * secrets, the fake PayHere merchant, plain-http or localhost URLs, wildcard CORS. One clear message lists every
 * problem, so a misconfigured deployment fails at boot instead of running insecurely.
 */
@Component
@Profile("prod")
public class ProductionGuard implements InitializingBean {

    private final AppProperties props;

    public ProductionGuard(AppProperties props) {
        this.props = props;
    }

    @Override
    public void afterPropertiesSet() {
        List<String> problems = problems(props);
        if (!problems.isEmpty()) {
            throw new IllegalStateException("Unsafe production configuration:\n - " + String.join("\n - ", problems));
        }
    }

    /** @return human-readable descriptions of every unsafe setting (empty if the configuration is acceptable) */
    static List<String> problems(AppProperties p) {
        List<String> problems = new ArrayList<>();

        if (!"postgres".equals(p.persistence())) {
            problems.add("app.persistence must be postgres in production (activate the postgres profile); "
                    + "in-memory data is lost on restart");
        }

        String jwtSecret = p.security().jwt().secret().toLowerCase(Locale.ROOT);
        if (jwtSecret.contains("dev-only") || jwtSecret.contains("changeme") || jwtSecret.contains("replace_me")) {
            problems.add("app.security.jwt.secret looks like a development value");
        }
        if (p.payments().merchantSecret().toLowerCase(Locale.ROOT).matches(".*(dev-only|replace_me).*")) {
            problems.add("app.payments.merchant-secret looks like a development value");
        }
        if ("1200000".equals(p.payments().merchantId())) {
            problems.add("app.payments.merchant-id is the fake development merchant");
        }
        for (String origin : p.cors().allowedOrigins()) {
            if (origin.equals("*") || !origin.startsWith("https://")) {
                problems.add("app.cors.allowed-origins must list https origins only (found: " + origin + ")");
            }
        }
        requireHttps(problems, "app.payments.notify-url", p.payments().notifyUrl());
        requireHttps(problems, "app.payments.return-url", p.payments().returnUrl());
        requireHttps(problems, "app.payments.cancel-url", p.payments().cancelUrl());
        requireHttps(problems, "app.frontend.base-url", p.frontend().baseUrl());
        return problems;
    }

    private static void requireHttps(List<String> problems, String name, String url) {
        if (url == null || !url.startsWith("https://")) {
            problems.add(name + " must be an https URL");
        }
    }
}
