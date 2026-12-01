package com.leadflow.product;

import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Exposes active insurance product catalog entries for authenticated users.
 */
@RestController
@RequestMapping("/api/products")
public class ProductController {

    private final ProductRepository productRepository;

    public ProductController(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    @GetMapping
    public ResponseEntity<List<ProductDto>> listActiveProducts() {
        List<ProductDto> products = productRepository.findByActiveTrueOrderByIdAsc()
                .stream()
                .map(ProductDto::from)
                .toList();
        return ResponseEntity.ok(products);
    }
}
