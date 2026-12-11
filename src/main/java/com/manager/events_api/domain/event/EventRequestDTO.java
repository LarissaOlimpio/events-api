package com.manager.events_api.domain.event;

import com.manager.events_api.domain.address.AddressRequestDTO;

import java.time.OffsetDateTime;
import java.math.BigDecimal;
import java.util.UUID;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.DecimalMin;

public record EventRequestDTO(
        @NotBlank(message = "Title is required")
        @Size(min = 3, max = 255, message = "Title must be between 3 and 100 characters")
        String title,

        @NotBlank(message = "Description is required")
        String description,

        @NotNull(message = "Date is required")
        @Future(message = "Event date must be in the future")
        OffsetDateTime date,

        @NotNull(message = "Remote status is required")
        Boolean remote,

        @NotNull(message = "Url is required")
        String eventUrl,

        AddressRequestDTO address,
        @NotNull @DecimalMin("0.00") BigDecimal price,
        @NotNull EventCategory category,
        UUID organizationId) {
    public EventRequestDTO(String title, String description, OffsetDateTime date, Boolean remote, String eventUrl,
                           AddressRequestDTO address, BigDecimal price, EventCategory category) {
        this(title, description, date, remote, eventUrl, address, price, category, null);
    }
}
