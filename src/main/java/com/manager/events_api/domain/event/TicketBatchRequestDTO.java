package com.manager.events_api.domain.event;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import java.math.BigDecimal;

public record TicketBatchRequestDTO(@NotBlank String name,
                                   @NotNull @DecimalMin("0.00") BigDecimal price,
                                   @Positive int totalQuantity,
                                   @PositiveOrZero int availableQuantity) {
}
