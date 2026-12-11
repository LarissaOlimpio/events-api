package com.manager.events_api.domain.event;

import com.manager.events_api.domain.address.Address;
import com.manager.events_api.domain.coupon.Coupon;
import com.manager.events_api.domain.user.User;
import jakarta.persistence.*;

import java.time.OffsetDateTime;
import java.time.Clock;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import com.manager.events_api.domain.organization.Organization;

@Entity
@Table(name = "events")
public class Event {

    @Id
    @GeneratedValue
    private UUID id;

    private String title;
    @Column(nullable = false, unique = true)
    private String slug;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private EventCategory category;
    private String description;
    private String eventUrl;
    private Boolean remote;
    private OffsetDateTime date;
    @Column(precision = 10, scale = 2)
    private BigDecimal price;
    @Enumerated(EnumType.STRING)
    @Column(name = "publication_status", nullable = false)
    private PublicationStatus publicationStatus = PublicationStatus.DRAFT;
    @OneToOne(cascade = CascadeType.ALL)
    @JoinColumn(name = "address_id", nullable = true)
    private Address address;
    @OneToMany(mappedBy = "event", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    private List<Coupon> coupons;
    @ManyToOne
    @JoinColumn(name = "user_id")
    private User owner;
    @ManyToOne(optional = false)
    @JoinColumn(name = "organization_id", nullable = false)
    private Organization organization;

    public Event() {
    }

    public UUID getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }
    public String getSlug() { return slug; }
    public void setSlug(String slug) { this.slug = slug; }
    public EventCategory getCategory() { return category; }
    public void setCategory(EventCategory category) { this.category = category; }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getEventUrl() {
        return eventUrl;
    }

    public void setEventUrl(String eventUrl) {
        this.eventUrl = eventUrl;
    }

    public Boolean getRemote() {
        return remote;
    }

    public void setRemote(Boolean remote) {
        this.remote = remote;
    }

    public OffsetDateTime getDate() {
        return date;
    }

    public void setDate(OffsetDateTime date) {
        this.date = date;
    }

    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }
    public PublicationStatus getPublicationStatus() { return publicationStatus; }
    public void setPublicationStatus(PublicationStatus publicationStatus) { this.publicationStatus = publicationStatus; }

    public Address getAddress() {
        return address;
    }

    public void setAddress(Address address) {
        this.address = address;
    }

    public List<Coupon> getCoupons() {
        return coupons;
    }

    public EventStatus getStatus(Clock clock) {
        return date.isBefore(OffsetDateTime.now(clock)) ? EventStatus.FINISHED : EventStatus.UPCOMING;
    }

    public User getOwner() {
        return owner;
    }

    public void setOwner(User owner) {
        this.owner = owner;
    }
    public Organization getOrganization() { return organization; }
    public void setOrganization(Organization organization) { this.organization = organization; }
}
