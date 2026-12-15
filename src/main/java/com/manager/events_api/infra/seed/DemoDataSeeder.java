package com.manager.events_api.infra.seed;

import com.manager.events_api.domain.address.AddressRequestDTO;
import com.manager.events_api.domain.event.EventCategory;
import com.manager.events_api.domain.event.EventRepository;
import com.manager.events_api.domain.event.EventRequestDTO;
import com.manager.events_api.domain.event.EventService;
import com.manager.events_api.domain.event.TicketBatch;
import com.manager.events_api.domain.event.TicketBatchRepository;
import com.manager.events_api.domain.event.PublicationStatus;
import com.manager.events_api.domain.user.Role;
import com.manager.events_api.domain.user.User;
import com.manager.events_api.domain.user.UserRepository;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.math.BigDecimal;
import java.util.List;
import com.manager.events_api.domain.organization.Organization;
import com.manager.events_api.domain.organization.OrganizationRepository;
import com.manager.events_api.domain.organization.OrganizationStatus;

@Component
@ConditionalOnProperty(name = "app.seed.enabled", havingValue = "true", matchIfMissing = true)
public class DemoDataSeeder implements ApplicationRunner {
    public static final int DEMO_UPCOMING_EVENT_COUNT = 24;
    public static final int DEMO_FINISHED_EVENT_COUNT = 2;
    public static final int ACME_UPCOMING_EVENT_COUNT = 6;
    public static final int ACME_FINISHED_EVENT_COUNT = 1;
    private static final String PASSWORD = "Senha@123";

    private final UserRepository users;
    private final EventRepository events;
    private final PasswordEncoder passwordEncoder;
    private final EventService eventService;
    private final Clock clock;
    private final OrganizationRepository organizations;
    private final TicketBatchRepository ticketBatches;

    public DemoDataSeeder(UserRepository users, EventRepository events, PasswordEncoder passwordEncoder,
                          EventService eventService, Clock clock, OrganizationRepository organizations, TicketBatchRepository ticketBatches) {
        this.users = users;
        this.events = events;
        this.passwordEncoder = passwordEncoder;
        this.eventService = eventService;
        this.clock = clock;
        this.organizations = organizations;
        this.ticketBatches = ticketBatches;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        ensureUser("Administração", "admin@example.com", Role.ADMIN);
        Organization organization = organizations.findAll().stream().filter(o -> o.getName().equals("Demo Org")).findFirst()
                .orElseGet(() -> organizations.save(new Organization("Demo Org", OrganizationStatus.APPROVED)));
        User organizer = ensureUser("Organizador de Eventos", "organizer@example.com", Role.ORGANIZER);
        boolean organizationChanged = false;
        if (organization.getStatus() != OrganizationStatus.APPROVED) {
            organization.setStatus(OrganizationStatus.APPROVED);
            organizationChanged = true;
        }
        if (organizer.getOrganization() == null
                || !organization.getId().equals(organizer.getOrganization().getId())) {
            organizer.setOrganization(organization);
            users.save(organizer);
        }
        if (organization.getContactName() == null) {
            organization.setContactName(organizer.getName());
            organizationChanged = true;
        }
        if (organization.getContactEmail() == null) {
            organization.setContactEmail(organizer.getEmail());
            organizationChanged = true;
        }
        if (organizationChanged) organizations.save(organization);
        Organization acme = organizations.findAll().stream().filter(o -> o.getName().equals("Acme Eventos")).findFirst()
                .orElseGet(() -> organizations.save(new Organization("Acme Eventos", OrganizationStatus.APPROVED)));
        boolean acmeChanged = false;
        if (acme.getStatus() != OrganizationStatus.APPROVED) {
            acme.setStatus(OrganizationStatus.APPROVED);
            acmeChanged = true;
        }
        if (!"Marina Costa".equals(acme.getContactName())) {
            acme.setContactName("Marina Costa");
            acmeChanged = true;
        }
        if (!"marina@example.com".equals(acme.getContactEmail())) {
            acme.setContactEmail("marina@example.com");
            acmeChanged = true;
        }
        if (acmeChanged) organizations.save(acme);
        User marina = ensureUser("Marina Costa", "marina@example.com", Role.ORGANIZER);
        if (marina.getOrganization() == null
                || !acme.getId().equals(marina.getOrganization().getId())) {
            marina.setOrganization(acme);
            users.save(marina);
        }
        OffsetDateTime now = OffsetDateTime.now(clock);

        if (events.countByOrganizationIdAndDateGreaterThanEqual(acme.getId(), now) == 0) {
            for (int i = 1; i <= ACME_UPCOMING_EVENT_COUNT; i++) {
                OffsetDateTime date = now.plusDays(i * 20L);
                String title = "Acme Eventos " + i;
                create(marina, new SeedEvent(title, EventCategory.TECHNOLOGY, "S\u00e3o Paulo", "SP",
                        "Centro de Eventos", "Avenida Paulista, 1000", 100, i * 20, false), date, false);
            }
        }

        OffsetDateTime finishedDate = now.minusDays(30);
        if (events.countByOrganizationIdAndDateLessThan(acme.getId(), now) == 0) {
            create(marina, new SeedEvent("Acme Eventos Encerrado", EventCategory.MUSIC,
                    "S\u00e3o Paulo", "SP", "Centro de Eventos", "Avenida Paulista, 1000",
                    100, 30, false), finishedDate, true);
        }

        if (events.countByOrganizationIdAndDateGreaterThanEqual(organization.getId(), now) == 0) {
            seedUpcoming(organizer, now);
        }
        if (events.countByOrganizationIdAndDateLessThan(organization.getId(), now) == 0) {
            seedFinished(organizer, now);
        }
    }

    private User ensureUser(String name, String email, Role role) {
        return users.findByEmail(email).orElseGet(() -> {
            User user = new User();
            user.setName(name);
            user.setEmail(email);
            user.setPassword(passwordEncoder.encode(PASSWORD));
            user.setRole(role);
            return users.save(user);
        });
    }

    private void seedUpcoming(User owner, OffsetDateTime now) {
        List<SeedEvent> events = List.of(
                new SeedEvent("Festival Sons da Cidade", EventCategory.MUSIC, "São Paulo", "SP", "Parque Villa-Lobos", "Avenida Professor Fonseca Rodrigues, 2001", 180, 5, false),
                new SeedEvent("Conferência Brasil Digital", EventCategory.TECHNOLOGY, "Rio de Janeiro", "RJ", "Museu do Amanhã", "Praça Mauá, 1", 240, 10, false),
                new SeedEvent("Festa Arco-Íris", EventCategory.PARTY, "Belo Horizonte", "MG", "A Autêntica", "Rua Álvares Maciel, 312", 75, 15, false),
                new SeedEvent("Sabores da Bahia", EventCategory.FOOD, "Salvador", "BA", "Mercado do Rio Vermelho", "Largo da Mariquita, 1", 95, 20, false),
                new SeedEvent("Jazz no Cambuí", EventCategory.MUSIC, "Campinas", "SP", "Estação Cultura", "Praça Marechal Floriano, s/n", 120, 25, false),
                new SeedEvent("Curitiba Tech Summit", EventCategory.TECHNOLOGY, "Curitiba", "PR", "Ópera de Arame", "Rua João Gava, 920", 280, 30, false),
                new SeedEvent("Baile de Máscaras Tropical", EventCategory.PARTY, "São Paulo", "SP", "Casa das Caldeiras", "Avenida Francisco Matarazzo, 2000", 160, 35, false),
                new SeedEvent("Festival Café & Prosa", EventCategory.FOOD, "Rio de Janeiro", "RJ", "Armazém da Utopia", "Avenida Rodrigues Alves, s/n", 65, 40, false),
                new SeedEvent("Ritmos de Minas", EventCategory.MUSIC, "Belo Horizonte", "MG", "Palácio das Artes", "Avenida Afonso Pena, 1537", 140, 45, false),
                new SeedEvent("Encontro de Startups do Nordeste", EventCategory.TECHNOLOGY, "Salvador", "BA", "Centro de Convenções de Salvador", "Avenida Octávio Mangabeira, 5490", 210, 50, false),
                new SeedEvent("Festa Junina das Nações", EventCategory.PARTY, "Campinas", "SP", "Estação Cultura", "Praça Marechal Floriano, s/n", 55, 55, false),
                new SeedEvent("Rota dos Sabores Paranaenses", EventCategory.FOOD, "Curitiba", "PR", "Mercado Municipal de Curitiba", "Avenida Sete de Setembro, 1865", 85, 60, false),
                new SeedEvent("Samba ao Pôr do Sol", EventCategory.MUSIC, "Rio de Janeiro", "RJ", "Fundição Progresso", "Rua dos Arcos, 24", 100, 65, false),
                new SeedEvent("Tecnologia que Transforma", EventCategory.TECHNOLOGY, "São Paulo", "SP", "Instituto Tomie Ohtake", "Rua dos Coropés, 88", 300, 70, false),
                new SeedEvent("Noite Neon", EventCategory.PARTY, "Belo Horizonte", "MG", "Distrital", "Rua Opala, 55", 90, 75, false),
                new SeedEvent("Cozinha de Rua Brasileira", EventCategory.FOOD, "Salvador", "BA", "Casa do Carnaval da Bahia", "Praça Ramos de Queirós, s/n", 70, 80, false),
                new SeedEvent("Orquestra na Praça", EventCategory.MUSIC, "Campinas", "SP", "Concha Acústica do Taquaral", "Avenida Heitor Penteado, 1671", 130, 85, false),
                new SeedEvent("Fórum de Inteligência Artificial", EventCategory.TECHNOLOGY, "Curitiba", "PR", "Campus da Indústria", "Avenida Comendador Franco, 1341", 260, 90, false),
                new SeedEvent("Baile dos Encontros", EventCategory.PARTY, "São Paulo", "SP", "Audio", "Avenida Francisco Matarazzo, 694", 190, 95, false),
                new SeedEvent("Festival de Queijos & Vinhos", EventCategory.FOOD, "Rio de Janeiro", "RJ", "Jardim Botânico", "Rua Jardim Botânico, 1008", 220, 100, false),
                new SeedEvent("Rock na Serra", EventCategory.MUSIC, "Belo Horizonte", "MG", "Serraria Souza Pinto", "Avenida Assis Chateaubriand, 809", 170, 110, false),
                new SeedEvent("Encontro Online de Produção Musical", EventCategory.MUSIC, null, null, null, null, 40, 25, true),
                new SeedEvent("Webinar de Inovação em Saúde", EventCategory.TECHNOLOGY, null, null, null, null, 60, 110, true)
        );

        for (SeedEvent event : events) create(owner, event, now.plusDays(event.daysAhead()), false);
        create(owner, new SeedEvent("Festa Virtual Brasil Afetivo", EventCategory.PARTY, null, null, null, null, 50, 170, true), now.plusDays(170), false);
    }

    private void seedFinished(User owner, OffsetDateTime now) {
        create(owner, new SeedEvent("Memórias do Samba Paulistano", EventCategory.MUSIC, "São Paulo", "SP", "Casa de Cultura", "Rua Heitor Penteado, 1000", 80, 45, false), now.minusDays(45), true);
        create(owner, new SeedEvent("Mostra Gastronômica de Outono", EventCategory.FOOD, "Curitiba", "PR", "Mercado Municipal de Curitiba", "Avenida Sete de Setembro, 1865", 125, 12, false), now.minusDays(12), true);
    }

    private void create(User owner, SeedEvent seed, OffsetDateTime date, boolean finished) {
        AddressRequestDTO address = seed.remote() ? null : new AddressRequestDTO(seed.city(), seed.uf(), seed.venue(), seed.addressLine());
        EventRequestDTO data = new EventRequestDTO(seed.title(),
                "Uma experiência especial para celebrar a cultura, as ideias e os encontros do Brasil.",
                date, seed.remote(), "https://example.com/eventos", address,
                seed.category());
        var event = finished ? eventService.createFinishedEvent(data, owner) : eventService.createEvent(data, owner);
        event.setPublicationStatus(PublicationStatus.PUBLISHED);
        events.save(event);
        ticketBatches.saveAll(List.of(batch(event, "Lote 1", seed.price(), finished ? 0 : 100),
                batch(event, "Lote 2", seed.price() + 25, finished ? 0 : 50)));
    }

    private TicketBatch batch(com.manager.events_api.domain.event.Event event, String name, int price, int available) {
        TicketBatch batch = new TicketBatch();
        batch.setEvent(event);
        batch.setName(name);
        batch.setPrice(BigDecimal.valueOf(price));
        batch.setTotalQuantity(100);
        batch.setAvailableQuantity(available);
        return batch;
    }

    private record SeedEvent(String title, EventCategory category, String city, String uf, String venue,
                             String addressLine, int price, int daysAhead, boolean remote) {}
}
