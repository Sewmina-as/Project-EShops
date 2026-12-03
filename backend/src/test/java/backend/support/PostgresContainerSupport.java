package backend.support;

import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.utility.DockerImageName;

/**
 * Starts one throw-away PostgreSQL container per test run (shared by all tests that need it). Tests that use it
 * are skipped automatically when Docker is not available, so the normal build never depends on Docker.
 */
public final class PostgresContainerSupport {

    private static GenericContainer<?> container;

    private PostgresContainerSupport() {
    }

    /** Caller provisions a disposable database and supplies the Spring datasource settings. */
    public static boolean useExternalDatabase() {
        return Boolean.parseBoolean(System.getenv("ESHOP_TEST_DATABASE"));
    }

    public static boolean databaseAvailable() {
        return useExternalDatabase() || isDockerAvailable();
    }

    /** @return true if a Docker daemon can be reached */
    public static boolean isDockerAvailable() {
        try {
            return DockerClientFactory.instance().isDockerAvailable();
        } catch (Throwable e) {
            return false;
        }
    }

    private static synchronized GenericContainer<?> container() {
        if (container == null) {
            container = new GenericContainer<>(DockerImageName.parse("postgres:16-alpine"))
                    .withEnv("POSTGRES_DB", "shopkart")
                    .withEnv("POSTGRES_USER", "shopkart")
                    .withEnv("POSTGRES_PASSWORD", "shopkart")
                    .withExposedPorts(5432)
                    .waitingFor(Wait.forLogMessage(".*database system is ready to accept connections.*\\s", 2));
            container.start(); // stopped automatically when the test JVM ends
        }
        return container;
    }

    public static String jdbcUrl() {
        GenericContainer<?> c = container();
        return "jdbc:postgresql://" + c.getHost() + ":" + c.getMappedPort(5432) + "/shopkart";
    }

    public static String username() {
        return "shopkart";
    }

    public static String password() {
        return "shopkart";
    }
}
