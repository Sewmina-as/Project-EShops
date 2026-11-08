package backend.service;

import backend.dto.ProductResponse;
import backend.exception.ResourceNotFoundException;
import backend.repository.ProductRepository;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Business logic for reading products.
 *
 * <p>Replaces the former {@code productListHomePageService} (class names must be
 * UpperCamelCase). Throws {@link ResourceNotFoundException} for unknown ids; the global
 * exception handler turns that into a 404 problem response. Transaction boundaries
 * ({@code @Transactional(readOnly = true)}) are added when the database is connected.
 */
@Service
public class ProductService {

    private final ProductRepository productRepository;

    public ProductService(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    /** @return every product as an API DTO */
    public List<ProductResponse> getAllProducts() {
        return productRepository.findAll().stream().map(ProductResponse::from).toList();
    }

    /**
     * @param id product id
     * @return the matching product
     * @throws ResourceNotFoundException if no product has this id
     */
    public ProductResponse getProductById(Long id) {
        return productRepository.findById(id)
                .map(ProductResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException("Product", id));
    }
}
