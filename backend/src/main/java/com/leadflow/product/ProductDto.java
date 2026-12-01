package com.leadflow.product;

/**
 * Public/authenticated projection of an insurance product.
 */
public record ProductDto(
        Long id,
        ProductCode productCode,
        String productName,
        String description,
        boolean active
) {
    public static ProductDto from(Product product) {
        return new ProductDto(
                product.getId(),
                product.getProductCode(),
                product.getProductName(),
                product.getDescription(),
                product.isActive()
        );
    }
}
