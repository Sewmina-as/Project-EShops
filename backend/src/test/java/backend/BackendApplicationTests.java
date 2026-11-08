package backend;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

/** Smoke test: the full application context starts and all configuration binds/validates. */
@SpringBootTest
class BackendApplicationTests {

    @Test
    void contextLoads() {
        // Passing means every bean wired and app.* properties passed validation.
    }
}
