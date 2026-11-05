package backend.Controllers;

import backend.Models.Product;
import backend.Services.productListHomePageService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/products")
public class ProductListHomePageController {

    private final productListHomePageService productListHomePageService;

    public ProductListHomePageController(productListHomePageService productListHomePageService) {
        this.productListHomePageService = productListHomePageService;
    }

    @GetMapping
    public List<Product> getAllProducts() {
        return productListHomePageService.getAllProducts();
    }

    @GetMapping("/{id}")
    public Product getProductById(@PathVariable Long id) {
        return productListHomePageService.getProductById(id);
    }
}
