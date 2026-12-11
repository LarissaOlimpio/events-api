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
        organizer.setOrganization(organization);
        users.save(organizer);
        OffsetDateTime now = OffsetDateTime.now(clock);

        if (!events.existsByDateGreaterThanEqual(now)) {
            seedUpcoming(organizer, now);
        }
        if (!events.existsByDateLessThan(now)) {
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
