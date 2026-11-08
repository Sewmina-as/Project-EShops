package backend.service;

import backend.dto.ProductResponse;
import backend.exception.ErrorCode;
import backend.exception.ResourceNotFoundException;
import backend.repository.InMemoryProductRepository;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Unit tests for {@link ProductService} against the in-memory dummy repository. */
class ProductServiceTest {

    private final ProductService service = new ProductService(new InMemoryProductRepository());

    @Test
    void returnsAllProducts() {
        assertThat(service.getAllProducts()).hasSize(10);
    }

    @Test
    void returnsProductById() {
        ProductResponse p = service.getProductById(1L);
        assertThat(p.name()).isEqualTo("iPhone 15 Smartphone");
    }

    @Test
    void throwsNotFoundForUnknownId() {
        assertThatThrownBy(() -> service.getProductById(999L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Product not found with id 999")
                .extracting(e -> ((ResourceNotFoundException) e).getErrorCode())
                .isEqualTo(ErrorCode.RESOURCE_NOT_FOUND);
    }
}
