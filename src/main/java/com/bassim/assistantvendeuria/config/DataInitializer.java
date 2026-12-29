package com.bassim.assistantvendeuria.config;

import com.bassim.assistantvendeuria.entities.Category;
import com.bassim.assistantvendeuria.entities.Conversation;
import com.bassim.assistantvendeuria.entities.Customer;
import com.bassim.assistantvendeuria.entities.Message;
import com.bassim.assistantvendeuria.entities.Order;
import com.bassim.assistantvendeuria.entities.OrderItem;
import com.bassim.assistantvendeuria.entities.Product;
import com.bassim.assistantvendeuria.entities.Role;
import com.bassim.assistantvendeuria.entities.Stock;
import com.bassim.assistantvendeuria.entities.StockMovement;
import com.bassim.assistantvendeuria.entities.User;
import com.bassim.assistantvendeuria.enums.ConversationStatus;
import com.bassim.assistantvendeuria.enums.MessageType;
import com.bassim.assistantvendeuria.enums.MovementType;
import com.bassim.assistantvendeuria.enums.OrderStatus;
import com.bassim.assistantvendeuria.enums.RoleName;
import com.bassim.assistantvendeuria.enums.SenderType;
import com.bassim.assistantvendeuria.repositories.CategoryRepository;
import com.bassim.assistantvendeuria.repositories.ConversationRepository;
import com.bassim.assistantvendeuria.repositories.CustomerRepository;
import com.bassim.assistantvendeuria.repositories.MessageRepository;
import com.bassim.assistantvendeuria.repositories.OrderRepository;
import com.bassim.assistantvendeuria.repositories.ProductRepository;
import com.bassim.assistantvendeuria.repositories.RoleRepository;
import com.bassim.assistantvendeuria.repositories.StockMovementRepository;
import com.bassim.assistantvendeuria.repositories.StockRepository;
import com.bassim.assistantvendeuria.repositories.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Remplit la base avec un jeu de donnees de demonstration dans le domaine electronique :
 * 3 utilisateurs dashboard (ADMIN, SELLER, USER), 6 categories (PC, Telephones, Souris,
 * Claviers, Casques, Accessoires), 8 clients, 15 produits, 15 stocks, 15 mouvements de stock,
 * 8 commandes et 8 conversations Telegram.
 *
 * La synchronisation des utilisateurs supprime les anciens comptes de demonstration
 * et garantit la presence des 3 comptes bassim1/2/3@gmail.com.
 */
@Component
public class DataInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);
    private static final String DEMO_PASSWORD = "Password123!";
    private static final Set<String> DASHBOARD_USER_EMAILS = Set.of(
            "bassim1@gmail.com",
            "bassim2@gmail.com",
            "bassim3@gmail.com"
    );

    private final RoleRepository roleRepository;
    private final UserRepository userRepository;
    private final CategoryRepository categoryRepository;
    private final CustomerRepository customerRepository;
    private final ProductRepository productRepository;
    private final StockRepository stockRepository;
    private final StockMovementRepository stockMovementRepository;
    private final OrderRepository orderRepository;
    private final ConversationRepository conversationRepository;
    private final MessageRepository messageRepository;
    private final PasswordEncoder passwordEncoder;

    public DataInitializer(RoleRepository roleRepository,
                           UserRepository userRepository,
                           CategoryRepository categoryRepository,
                           CustomerRepository customerRepository,
                           ProductRepository productRepository,
                           StockRepository stockRepository,
                           StockMovementRepository stockMovementRepository,
                           OrderRepository orderRepository,
                           ConversationRepository conversationRepository,
                           MessageRepository messageRepository,
                           PasswordEncoder passwordEncoder) {
        this.roleRepository = roleRepository;
        this.userRepository = userRepository;
        this.categoryRepository = categoryRepository;
        this.customerRepository = customerRepository;
        this.productRepository = productRepository;
        this.stockRepository = stockRepository;
        this.stockMovementRepository = stockMovementRepository;
        this.orderRepository = orderRepository;
        this.conversationRepository = conversationRepository;
        this.messageRepository = messageRepository;
        this.passwordEncoder = passwordEncoder;
    }


    @Override
    @Transactional
    public void run(String... args) {
        Role userRole = ensureRole(RoleName.USER);
        Role adminRole = ensureRole(RoleName.ADMIN);
        Role sellerRole = ensureRole(RoleName.SELLER);

        seedUsers(adminRole, sellerRole, userRole);

        boolean hasLegacyDemoCatalog = productRepository.findAll().stream()
                .anyMatch(product -> product.getSku() != null && product.getSku().startsWith("DEMO-PROD-"));

        if (categoryRepository.count() > 0 && !hasLegacyDemoCatalog) {
            log.info("Donnees de demonstration deja presentes : initialisation du catalogue ignoree.");
            return;
        }

        if (hasLegacyDemoCatalog) {
            clearCatalogAndActivity();
            log.info("Ancien catalogue de demonstration supprime pour migration vers le catalogue electronique.");
        }

        List<Category> categories = seedCategories();
        List<Customer> customers = seedCustomers();
        List<Product> products = seedProducts(categories);
        seedStocks(products);
        seedStockMovements(products);
        seedOrders(customers, products);
        List<Conversation> conversations = seedConversations(customers, userRepository.findAll());
        seedMessages(conversations);

        int orderItems = orderRepository.findAll().stream()
                .mapToInt(order -> order.getItems().size())
                .sum();

        log.info("Donnees de demonstration initialisees : {} utilisateurs, {} categories, {} clients, "
                        + "{} produits, {} stocks, {} mouvements, {} commandes, {} lignes de commande, "
                        + "{} conversations, {} messages.",
                userRepository.count(), categoryRepository.count(), customerRepository.count(),
                productRepository.count(), stockRepository.count(), stockMovementRepository.count(),
                orderRepository.count(), orderItems, conversationRepository.count(), messageRepository.count());
    }

    private void clearCatalogAndActivity() {
        messageRepository.deleteAllInBatch();
        conversationRepository.deleteAllInBatch();
        orderRepository.deleteAll();
        orderRepository.flush();
        stockMovementRepository.deleteAllInBatch();
        stockRepository.deleteAllInBatch();
        productRepository.deleteAllInBatch();
        customerRepository.deleteAllInBatch();
        categoryRepository.deleteAllInBatch();
    }

    private Role ensureRole(RoleName roleName) {
        return roleRepository.findByRole(roleName).orElseGet(() -> {
            Role role = new Role();
            role.setRole(roleName);
            return roleRepository.save(role);
        });
    }

    private void seedUsers(Role adminRole, Role sellerRole, Role userRole) {
        boolean allDashboardUsersExist = DASHBOARD_USER_EMAILS.stream()
                .allMatch(userRepository::existsByEmail);

        User adminUser = ensureDashboardUser("Bassim", "Admin", "bassim1@gmail.com", adminRole);
        User sellerUser = ensureDashboardUser("Bassim", "Seller", "bassim2@gmail.com", sellerRole);
        ensureDashboardUser("Bassim", "User", "bassim3@gmail.com", userRole);

        List<User> oldUsers = userRepository.findAll().stream()
                .filter(user -> shouldDeleteOldUser(user, allDashboardUsersExist))
                .toList();

        if (!oldUsers.isEmpty()) {
            detachOldUserReferences(oldUsers, sellerUser != null ? sellerUser : adminUser);
            userRepository.deleteAll(oldUsers);
            log.info("Anciens utilisateurs dashboard supprimes : {}", oldUsers.size());
        }
    }

    private User ensureDashboardUser(String firstname, String lastname, String email, Role role) {
        return userRepository.findByEmail(email).map(existing -> {
            if (existing.getPassword() == null
                    || !passwordEncoder.matches(DEMO_PASSWORD, existing.getPassword())) {
                existing.setPassword(passwordEncoder.encode(DEMO_PASSWORD));
                log.info("Mot de passe du compte de demonstration {} resynchronise.", email);
                return userRepository.save(existing);
            }
            return existing;
        }).orElseGet(() -> {
            User user = User.builder()
                    .firstname(firstname)
                    .lastname(lastname)
                    .email(email)
                    .password(passwordEncoder.encode(DEMO_PASSWORD))
                    .build();
            user.getRoles().add(role);
            return userRepository.save(user);
        });
    }

    private boolean shouldDeleteOldUser(User user, boolean allDashboardUsersExist) {
        String email = user.getEmail();
        if (email != null && DASHBOARD_USER_EMAILS.contains(email)) {
            return false;
        }
        if (!allDashboardUsersExist) {
            return true;
        }
        return email != null && email.endsWith("@assistant-vendeur.com");
    }

    private void detachOldUserReferences(List<User> oldUsers, User replacementAgent) {
        Set<String> oldUserIds = oldUsers.stream()
                .map(User::getId)
                .collect(Collectors.toSet());

        List<Conversation> updatedConversations = new ArrayList<>();
        for (Conversation conversation : conversationRepository.findAll()) {
            User assignedAgent = conversation.getAssignedAgent();
            if (assignedAgent != null && oldUserIds.contains(assignedAgent.getId())) {
                conversation.setAssignedAgent(replacementAgent);
                updatedConversations.add(conversation);
            }
        }
        if (!updatedConversations.isEmpty()) {
            conversationRepository.saveAll(updatedConversations);
        }

        List<Message> updatedMessages = new ArrayList<>();
        for (Message message : messageRepository.findAll()) {
            User sentBy = message.getSentBy();
            if (sentBy != null && oldUserIds.contains(sentBy.getId())) {
                message.setSentBy(message.getSenderType() == SenderType.HUMAN ? replacementAgent : null);
                updatedMessages.add(message);
            }
        }
        if (!updatedMessages.isEmpty()) {
            messageRepository.saveAll(updatedMessages);
        }
    }

    private List<Category> seedCategories() {
        List<Category> categories = new ArrayList<>();
        categories.add(category("PC & Ordinateurs", "PC portables, ultrabooks et PC gaming"));
        categories.add(category("Telephones & Smartphones", "Smartphones 5G Android et iPhone"));
        categories.add(category("Souris", "Souris gaming, sans fil et ergonomiques"));
        categories.add(category("Claviers", "Claviers mecaniques, sans fil et bureautiques"));
        categories.add(category("Casques & Audio", "Casques Bluetooth ANC, gaming et ecouteurs"));
        categories.add(category("Accessoires", "Chargeurs rapides GaN, hubs USB-C, tapis et supports"));
        return categoryRepository.saveAll(categories);
    }

    private List<Customer> seedCustomers() {
        List<Customer> customers = new ArrayList<>();
        customers.add(customer("Yassine El Amrani", "200000001", "yassine_tech", "+21266123401"));
        customers.add(customer("Salma Bennani", "200000002", "salma_dev", "+21266123402"));
        customers.add(customer("Hamza Chraibi", "200000003", "hamza_gamer", "+21266123403"));
        customers.add(customer("Nour El Houda Idrissi", "200000004", "nour_design", "+21266123404"));
        customers.add(customer("Omar Tazi", "200000005", "omar_tazi", "+21266123405"));
        customers.add(customer("Kenza Berrada", "200000006", "kenza_b", "+21266123406"));
        customers.add(customer("Mehdi Alaoui", "200000007", "mehdi_pro", "+21266123407"));
        customers.add(customer("Imane Fassi", "200000008", "imane_f", "+21266123408"));
        return customerRepository.saveAll(customers);
    }

    private List<Product> seedProducts(List<Category> categories) {
        Category pc = categories.get(0);
        Category phones = categories.get(1);
        Category mice = categories.get(2);
        Category keyboards = categories.get(3);
        Category headsets = categories.get(4);
        Category accessories = categories.get(5);

        List<Product> products = new ArrayList<>();
        products.add(product("PC-HP-PAV15", "HP Pavilion 15",
                "PC portable 15.6\" FHD, Intel Core i5-1335U, 16 Go RAM, 512 Go SSD", "7490.00", true, pc));
        products.add(product("PC-DELL-XPS13", "Dell XPS 13",
                "Ultrabook 13.4\" FHD+, Intel Core i7, 16 Go RAM, 512 Go SSD", "13900.00", true, pc));
        products.add(product("PC-LEN-LOQ15", "Lenovo LOQ 15 Gaming",
                "PC portable gaming 15.6\" 144Hz, Ryzen 7, RTX 4060, 16 Go RAM", "11990.00", true, pc));

        products.add(product("TEL-SAM-A55", "Samsung Galaxy A55 5G",
                "Smartphone 128 Go, 8 Go RAM, ecran Super AMOLED 6.6\" 120Hz", "4290.00", true, phones));
        products.add(product("TEL-IPH-15", "Apple iPhone 15",
                "Smartphone 128 Go, puce A16 Bionic, USB-C, ecran Super Retina 6.1\"", "9890.00", true, phones));
        products.add(product("TEL-XIA-RN13P", "Xiaomi Redmi Note 13 Pro",
                "Smartphone 256 Go, 8 Go RAM, camera 200 MP, charge rapide 67W", "3190.00", true, phones));

        products.add(product("SOU-LOG-MX3S", "Logitech MX Master 3S",
                "Souris sans fil ergonomique 8000 DPI, Bluetooth & USB-C silencieuse", "1090.00", true, mice));
        products.add(product("SOU-LOG-G305", "Logitech G305 Lightspeed",
                "Souris gaming sans fil capteur HERO 12000 DPI, autonomie 250h", "549.00", true, mice));

        products.add(product("CLA-LOG-K380", "Logitech K380 Multi-Device",
                "Clavier sans fil compact Bluetooth AZERTY pour PC, tablette et smartphone", "450.00", true, keyboards));
        products.add(product("CLA-KEY-K2V2", "Keychron K2 V2 Mecanique",
                "Clavier mecanique sans fil RGB AZERTY, switchs Gateron Brown", "1150.00", true, keyboards));

        products.add(product("CAS-SONY-XM5", "Sony WH-1000XM5",
                "Casque Bluetooth a reduction de bruit active ANC, autonomie 30h", "3690.00", true, headsets));
        products.add(product("CAS-HYP-CLD2", "HyperX Cloud II",
                "Casque gaming filaire son surround 7.1, micro anti-bruit detachable", "890.00", true, headsets));

        products.add(product("ACC-ANK-65W", "Chargeur Anker 65W GaN",
                "Chargeur rapide USB-C 3 ports compatible PC portable et smartphone", "390.00", true, accessories));
        products.add(product("ACC-UGR-HUB7", "Hub USB-C Ugreen 7-en-1",
                "Adaptateur HDMI 4K, 2x USB 3.0, lecteur SD/TF et Power Delivery 100W", "320.00", true, accessories));
        products.add(product("ACC-TAP-XL", "Tapis de souris Gaming XL",
                "Tapis antiderapant 900x400 mm bords cousus pour clavier et souris", "160.00", true, accessories));
        return productRepository.saveAll(products);
    }

    private void seedStocks(List<Product> products) {
        int[] quantities = {12, 4, 7, 18, 9, 22, 15, 25, 20, 11, 8, 16, 30, 24, 40};
        int[] minimums = {4, 5, 3, 5, 4, 6, 5, 6, 5, 4, 3, 5, 8, 6, 10};

        List<Stock> stocks = new ArrayList<>();
        for (int i = 0; i < products.size(); i++) {
            Stock stock = new Stock();
            stock.setProduct(products.get(i));
            stock.setQuantity(quantities[i]);
            stock.setMinimumQuantity(minimums[i]);
            stocks.add(stock);
        }
        stockRepository.saveAll(stocks);
    }

    private void seedStockMovements(List<Product> products) {
        List<StockMovement> movements = new ArrayList<>();
        for (int i = 0; i < products.size(); i++) {
            MovementType type = switch (i % 3) {
                case 0 -> MovementType.IN;
                case 1 -> MovementType.OUT;
                default -> MovementType.ADJUSTMENT;
            };

            StockMovement movement = new StockMovement();
            movement.setProduct(products.get(i));
            movement.setType(type);
            movement.setQuantity((i % 5) + 2);
            movement.setReason(switch (type) {
                case IN -> "Reapprovisionnement fournisseur tech";
                case OUT -> "Expedition commande client";
                case ADJUSTMENT -> "Controle inventaire rayon";
            });
            movement.setCreatedAt(LocalDateTime.now().minusDays(products.size() - i).withHour(10 + (i % 7)));
            movements.add(movement);
        }
        stockMovementRepository.saveAll(movements);
    }

    private void seedOrders(List<Customer> customers, List<Product> products) {
        int[][] orderRecipes = {
                {0, 6},    // HP Pavilion 15 + Logitech MX Master 3S
                {3, 12},   // Samsung Galaxy A55 + Chargeur Anker 65W
                {2, 7, 14},// Lenovo LOQ + Logitech G305 + Tapis XL
                {4, 10},   // iPhone 15 + Sony WH-1000XM5
                {9, 11},   // Keychron K2 + HyperX Cloud II
                {1, 13},   // Dell XPS 13 + Hub USB-C Ugreen
                {5, 12},   // Xiaomi Redmi Note 13 Pro + Chargeur Anker 65W
                {8, 6, 14} // Logitech K380 + MX Master 3S + Tapis XL
        };

        OrderStatus[] statuses = {
                OrderStatus.DELIVERED,
                OrderStatus.CONFIRMED,
                OrderStatus.PREPARING,
                OrderStatus.READY,
                OrderStatus.PENDING,
                OrderStatus.CONFIRMED,
                OrderStatus.DELIVERED,
                OrderStatus.PENDING
        };

        for (int i = 0; i < orderRecipes.length; i++) {
            Order order = new Order();
            order.setOrderNumber(String.format("ORD-TECH-%03d", i + 1));
            order.setCustomer(customers.get(i % customers.size()));
            order.setStatus(statuses[i]);
            order.setCreatedAt(LocalDateTime.now().minusDays(orderRecipes.length - 1 - i)
                    .withHour(10 + i).withMinute((i * 11) % 60));

            BigDecimal total = BigDecimal.ZERO;
            for (int prodIdx : orderRecipes[i]) {
                Product product = products.get(prodIdx);
                int qty = (prodIdx >= 12) ? 2 : 1;
                BigDecimal unitPrice = product.getPrice();
                BigDecimal subtotal = unitPrice.multiply(BigDecimal.valueOf(qty));

                OrderItem item = new OrderItem();
                item.setOrder(order);
                item.setProduct(product);
                item.setQuantity(qty);
                item.setUnitPrice(unitPrice);
                item.setSubtotal(subtotal);
                order.getItems().add(item);
                total = total.add(subtotal);
            }
            order.setTotal(total);
            orderRepository.save(order);
        }
    }

    private List<Conversation> seedConversations(List<Customer> customers, List<User> users) {
        List<User> agents = users.stream()
                .filter(user -> user.getRoles() != null && user.getRoles().stream()
                        .anyMatch(role -> role.getRole() == RoleName.ADMIN || role.getRole() == RoleName.SELLER))
                .toList();

        ConversationStatus[] statuses = {
                ConversationStatus.AI_ACTIVE,
                ConversationStatus.WAITING_AGENT,
                ConversationStatus.HUMAN_ACTIVE,
                ConversationStatus.AI_ACTIVE,
                ConversationStatus.CLOSED,
                ConversationStatus.WAITING_AGENT,
                ConversationStatus.HUMAN_ACTIVE,
                ConversationStatus.AI_ACTIVE
        };

        List<Conversation> conversations = new ArrayList<>();
        for (int i = 0; i < customers.size(); i++) {
            Conversation conversation = new Conversation();
            conversation.setCustomer(customers.get(i));
            conversation.setStatus(statuses[i]);

            LocalDateTime createdAt = LocalDateTime.now()
                    .minusDays(customers.size() - 1 - i)
                    .withHour(9 + i)
                    .withMinute((i * 13) % 60);
            conversation.setCreatedAt(createdAt);
            conversation.setUpdatedAt(createdAt.plusMinutes(15 + i * 3L));

            if (conversation.getStatus() == ConversationStatus.HUMAN_ACTIVE && !agents.isEmpty()) {
                conversation.setAssignedAgent(agents.get(i % agents.size()));
            }
            conversations.add(conversation);
        }
        return conversationRepository.saveAll(conversations);
    }

    private void seedMessages(List<Conversation> conversations) {
        String[] customerQuestions = {
                "Bonjour, vous avez un PC portable autour de 7500 DH pour le travail ?",
                "Salam, bghit nsewel 3la Samsung Galaxy A55 w chargeur rapide dyalo.",
                "Est-ce que la souris Logitech G305 et le clavier Keychron K2 sont en stock ?",
                "Je cherche un casque Bluetooth avec reduction de bruit pour les appels.",
                "Merci, j'ai bien recu mon Dell XPS 13 et le hub USB-C.",
                "Bonjour, je voudrais comparer iPhone 15 et Galaxy A55, puis parler a un vendeur.",
                "Quel clavier sans fil compact me conseillez-vous avec une souris ergonomique ?",
                "Vous avez des tapis de souris gaming XL et des casques HyperX ?"
        };

        String[] aiReplies = {
                "Bonjour ! Le HP Pavilion 15 (Core i5, 16 Go RAM, 512 Go SSD) est disponible a 7490.00 DH.",
                "Wa alaykum salam ! Le Samsung Galaxy A55 5G est a 4290.00 DH et le chargeur Anker 65W GaN a 390.00 DH.",
                "Oui, la Logitech G305 Lightspeed (549.00 DH) et le Keychron K2 V2 (1150.00 DH) sont disponibles.",
                "Je vous recommande le Sony WH-1000XM5 (3690.00 DH), excellent en reduction de bruit active.",
                "Avec plaisir ! N'hesitez pas si vous avez besoin d'autres accessoires.",
                "L'iPhone 15 (9890.00 DH) mise sur la puce A16 et iOS, le Galaxy A55 (4290.00 DH) offre un grand ecran AMOLED 120Hz.",
                "Le pack Logitech K380 (450.00 DH) + Logitech MX Master 3S (1090.00 DH) est ideal pour le multi-appareils.",
                "Oui ! Le tapis Gaming XL est a 160.00 DH et le casque HyperX Cloud II a 890.00 DH."
        };

        List<Message> messages = new ArrayList<>();
        for (int i = 0; i < conversations.size(); i++) {
            Conversation conversation = conversations.get(i);
            LocalDateTime start = conversation.getCreatedAt();

            messages.add(message(conversation, SenderType.CUSTOMER, MessageType.TEXT,
                    customerQuestions[i % customerQuestions.length], start));

            if (conversation.getStatus() != ConversationStatus.WAITING_AGENT) {
                messages.add(message(conversation, SenderType.AI, MessageType.TEXT,
                        aiReplies[i % aiReplies.length], start.plusMinutes(1)));
            }

            switch (conversation.getStatus()) {
                case WAITING_AGENT -> messages.add(message(conversation, SenderType.CUSTOMER, MessageType.TEXT,
                        "Je souhaite parler a un vendeur humain pour finaliser ma commande.", start.plusMinutes(2)));
                case HUMAN_ACTIVE -> messages.add(message(conversation, SenderType.HUMAN, MessageType.TEXT,
                        "Bonjour, je prends le relais pour confirmer les details de votre equipement.",
                        start.plusMinutes(3), conversation.getAssignedAgent()));
                case CLOSED -> messages.add(message(conversation, SenderType.SYSTEM, MessageType.TEXT,
                        "Conversation cloturee apres livraison.", start.plusMinutes(10)));
                default -> {
                }
            }
        }
        messageRepository.saveAll(messages);
    }

    private Message message(Conversation conversation, SenderType senderType, MessageType messageType,
                            String content, LocalDateTime createdAt) {
        return message(conversation, senderType, messageType, content, createdAt, null);
    }

    private Message message(Conversation conversation, SenderType senderType, MessageType messageType,
                            String content, LocalDateTime createdAt, User sentBy) {
        Message message = new Message();
        message.setConversation(conversation);
        message.setSenderType(senderType);
        message.setMessageType(messageType);
        message.setContent(content);
        message.setCreatedAt(createdAt);
        message.setSentBy(sentBy);
        return message;
    }

    private Category category(String name, String description) {
        Category category = new Category();
        category.setName(name);
        category.setDescription(description);
        return category;
    }

    private Customer customer(String fullName, String telegramChatId,
                              String telegramUsername, String phoneNumber) {
        Customer customer = new Customer();
        customer.setFullName(fullName);
        customer.setTelegramChatId(telegramChatId);
        customer.setTelegramUsername(telegramUsername);
        customer.setPhoneNumber(phoneNumber);
        return customer;
    }

    private Product product(String sku, String name, String description, String price,
                            boolean active, Category category) {
        Product product = new Product();
        product.setSku(sku);
        product.setName(name);
        product.setDescription(description);
        product.setPrice(new BigDecimal(price));
        product.setActive(active);
        product.setCategory(category);
        return product;
    }
}
