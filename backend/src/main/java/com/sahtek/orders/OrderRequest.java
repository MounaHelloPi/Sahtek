package com.sahtek.orders;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import java.util.List;

public record OrderRequest(@NotEmpty @Valid List<Item> items) {
    public record Item(@NotBlank String portionId, @Min(1) int quantity) {}
}
