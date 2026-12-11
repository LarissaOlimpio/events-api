package com.manager.events_api.domain.event;

import org.springframework.web.bind.annotation.*;
import java.util.List;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;

@RestController
@RequestMapping("/api/public/events")
@SecurityRequirements
public class PublicEventController {
    private final PublicEventQueryService service;
    public PublicEventController(PublicEventQueryService service) { this.service = service; }

    @GetMapping
    public PageResponse<EventSummaryDTO> list(@RequestParam(required = false) String q,
                                               @RequestParam(required = false) EventCategory category,
                                               @RequestParam(required = false) String city,
                                               @RequestParam(required = false) String order,
                                               @RequestParam(defaultValue = "0") int page,
                                               @RequestParam(defaultValue = "8") int size) {
        return service.list(q, category, city, order, page, size);
    }
    @GetMapping("/cities") public List<String> cities() { return service.cities(); }
    @GetMapping("/{slug}") public EventPublicDetailDTO detail(@PathVariable String slug) { return service.detail(slug); }
}
