package com.manager.events_api.domain.event;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.UUID;

@RestController
public class TicketBatchController {
    private final TicketBatchService service;

    public TicketBatchController(TicketBatchService service) { this.service = service; }

    @PostMapping("/api/event/{eventId}/batches")
    public ResponseEntity<TicketBatchResponseDTO> create(@PathVariable UUID eventId, @Valid @RequestBody TicketBatchRequestDTO data) {
        return ResponseEntity.ok(service.create(eventId, data));
    }

    @GetMapping("/api/event/{eventId}/batches")
    public List<TicketBatchResponseDTO> list(@PathVariable UUID eventId) { return service.list(eventId); }

    @PutMapping("/api/batch/{batchId}")
    public TicketBatchResponseDTO update(@PathVariable UUID batchId, @Valid @RequestBody TicketBatchRequestDTO data) {
        return service.update(batchId, data);
    }

    @DeleteMapping("/api/batch/{batchId}")
    public ResponseEntity<Void> delete(@PathVariable UUID batchId) {
        service.delete(batchId);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/api/event/{eventId}/publish")
    public ResponseEntity<Void> publish(@PathVariable UUID eventId) {
        service.publish(eventId);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/api/event/{eventId}/unpublish")
    public ResponseEntity<Void> unpublish(@PathVariable UUID eventId) {
        service.unpublish(eventId);
        return ResponseEntity.noContent().build();
    }
}
