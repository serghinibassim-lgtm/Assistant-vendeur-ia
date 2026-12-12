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

/**
 * Remplit la base avec un jeu de donnees de demonstration :
 * 15 utilisateurs, 15 categories, 15 clients, 15 produits, 15 stocks,
 * 15 mouvements de stock, 15 commandes et 15 lignes de commande.
 *
 * L'initialisation est idempotente : elle ne s'execute que si la table
 * categories est vide, et les comptes existants sont conserves.
 */
@Component
public class DataInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);
    private static final String DEMO_PASSWORD = "Password123!";
    private static final int TARGET_ROWS = 15;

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
        if (categoryRepository.count() > 0) {
            log.info("Donnees de demonstration deja presentes : initialisation ignoree.");
            return;
        }

        Role userRole = ensureRole(RoleName.USER);
        Role adminRole = ensureRole(RoleName.ADMIN);
        Role sellerRole = ensureRole(RoleName.SELLER);

        seedUsers(userRole, adminRole, sellerRole);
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

    private Role ensureRole(RoleName roleName) {
        return roleRepository.findByRole(roleName).orElseGet(() -> {
            Role role = new Role();
            role.setRole(roleName);
            return roleRepository.save(role);
        });
    }

    private void seedUsers(Role userRole, Role adminRole, Role sellerRole) {
        String[][] demoUsers = {
                {"Amina", "Diallo"},
                {"Youssef", "Benali"},
                {"Fatima", "Mint Ahmed"},
                {"Karim", "Traore"},
                {"Leila", "Haddad"},
                {"Omar", "Sy"},
                {"Nadia", "Cherif"},
                {"Moussa", "Diop"},
                {"Sara", "El Amrani"},
                {"Ibrahim", "Kane"},
                {"Chloe", "Martin"},
                {"Mehdi", "Bouazizi"},
                {"Aicha", "Mint Salem"}
        };

        String encodedPassword = passwordEncoder.encode(DEMO_PASSWORD);

        for (int i = 0; i < demoUsers.length && userRepository.count() < TARGET_ROWS; i++) {
            String email = "demo" + (i + 1) + "@assistant-vendeur.com";
            if (userRepository.existsByEmail(email)) {
                continue;
            }

            Role role = (i + 1) % 10 == 0 ? adminRole : (i + 1) % 5 == 0 ? sellerRole : userRole;

            User user = User.builder()
                    .firstname(demoUsers[i][0])
                    .lastname(demoUsers[i][1])
                    .email(email)
                    .password(encodedPassword)
                    .build();
            user.getRoles().add(role);
            userRepository.save(user);
        }
    }

    private List<Category> seedCategories() {
        List<Category> categories = new ArrayList<>();
        categories.add(category("Electronique", "Smartphones, ordinateurs et accessoires"));
        categories.add(category("Telephonie", "Telephones et accessoires mobiles"));
        categories.add(category("Informatique", "Ordinateurs portables et peripheriques"));
        categories.add(category("Mode Homme", "Vetements et accessoires pour hommes"));
        categories.add(category("Mode Femme", "Vetements et accessoires pour femmes"));
        categories.add(category("Chaussures", "Baskets, sandales et chaussures"));
        categories.add(category("Maison & Deco", "Meubles et decoration"));
        categories.add(category("Cuisine", "Ustensiles et electromenager"));
        categories.add(category("Beaute & Sante", "Cosmetiques et soins"));
        categories.add(category("Sport & Loisirs", "Equipements sportifs"));
        categories.add(category("Jouets & Enfants", "Jeux et articles pour enfants"));
        categories.add(category("Alimentation", "Produits alimentaires"));
        categories.add(category("Auto & Moto", "Accessoires pour vehicules"));
        categories.add(category("Bijoux & Montres", "Accessoires et montres"));
        categories.add(category("Livres & Papeterie", "Livres et fournitures"));
        return categoryRepository.saveAll(categories);
    }

    private List<Customer> seedCustomers() {
        List<Customer> customers = new ArrayList<>();
        customers.add(customer("Ahmed Ould Mohamed", "100000001", "ahmed_demo", "+22236123401"));
        customers.add(customer("Fatimetou Mint Sidi", "100000002", "fatimetou_demo", "+22236123402"));
        customers.add(customer("Moussa Ould Cheikh", "100000003", "moussa_demo", "+22236123403"));
        customers.add(customer("Aicha Mint Abdallah", "100000004", "aicha_demo", "+22236123404"));
        customers.add(customer("Yacoub Ould Ahmed", "100000005", "yacoub_demo", "+22236123405"));
        customers.add(customer("Mariem Mint Salem", "100000006", "mariem_demo", "+22236123406"));
        customers.add(customer("Sidi Ould Brahim", "100000007", "sidi_demo", "+22236123407"));
        customers.add(customer("Khadija Mint Ely", "100000008", "khadija_demo", "+22236123408"));
        customers.add(customer("Mohamed Ould Taleb", "100000009", "mohamed_demo", "+22236123409"));
        customers.add(customer("Zeinabou Mint Moulaye", "100000010", "zeinabou_demo", "+22236123410"));
        customers.add(customer("Cheikh Ould Dahi", "100000011", "cheikh_demo", "+22236123411"));
        customers.add(customer("Lalla Mint Boubacar", "100000012", "lalla_demo", "+22236123412"));
        customers.add(customer("Ismail Ould Mokhtar", "100000013", "ismail_demo", "+22236123413"));
        customers.add(customer("Mina Mint Ahmed", "100000014", "mina_demo", "+22236123414"));
        customers.add(customer("Abdallahi Ould Sidi", "100000015", "abdallahi_demo", "+22236123415"));
        return customerRepository.saveAll(customers);
    }

    private List<Product> seedProducts(List<Category> categories) {
        List<Product> products = new ArrayList<>();
        products.add(product("DEMO-PROD-001", "Samsung Galaxy A55",
                "Smartphone 128 Go, ecran AMOLED 6,6 pouces", "89900.00", true, categories.get(0)));
        products.add(product("DEMO-PROD-002", "iPhone 15",
                "Smartphone 128 Go, puce A16 Bionic", "249900.00", true, categories.get(1)));
        products.add(product("DEMO-PROD-003", "MacBook Air M3",
                "Ordinateur portable 13 pouces, 8 Go RAM, 256 Go SSD", "549900.00", true, categories.get(2)));
        products.add(product("DEMO-PROD-004", "Chemise en coton",
                "Chemise homme coupe regular, bleu marine", "4500.00", true, categories.get(3)));
        products.add(product("DEMO-PROD-005", "Robe en soie",
                "Robe femme elegante, taille M", "12000.00", true, categories.get(4)));
        products.add(product("DEMO-PROD-006", "Baskets Nike Air",
                "Chaussures de sport homme, pointure 42", "18500.00", true, categories.get(5)));
        products.add(product("DEMO-PROD-007", "Canape 3 places",
                "Canape tissu gris, structure en bois", "85000.00", true, categories.get(6)));
        products.add(product("DEMO-PROD-008", "Blender Moulinex",
                "Blender 1,5 L, 800 W, 6 vitesses", "15900.00", true, categories.get(7)));
        products.add(product("DEMO-PROD-009", "Parfum Dior Sauvage",
                "Eau de toilette 100 ml pour homme", "32000.00", true, categories.get(8)));
        products.add(product("DEMO-PROD-010", "Tapis de yoga",
                "Tapis antiderapant 183 x 61 cm", "3500.00", true, categories.get(9)));
        products.add(product("DEMO-PROD-011", "Lego City",
                "Coffret de construction 500 pieces", "9900.00", true, categories.get(10)));
        products.add(product("DEMO-PROD-012", "Dattes Medjool 1 kg",
                "Dattes premium calibre gros", "2500.00", true, categories.get(11)));
        products.add(product("DEMO-PROD-013", "Housse de siege auto",
                "Housse universelle en cuir synthetique", "7500.00", true, categories.get(12)));
        products.add(product("DEMO-PROD-014", "Montre Casio Edifice",
                "Montre homme acier inoxydable, chronographe", "6900.00", true, categories.get(13)));
        products.add(product("DEMO-PROD-015", "Cahier A4 200 pages",
                "Cahier relie, papier 80 g/m2", "350.00", true, categories.get(14)));
        return productRepository.saveAll(products);
    }

    private void seedStocks(List<Product> products) {
        List<Stock> stocks = new ArrayList<>();
        for (int i = 0; i < products.size(); i++) {
            Stock stock = new Stock();
            stock.setProduct(products.get(i));
            stock.setQuantity(20 + i * 5);
            stock.setMinimumQuantity(5 + i);
            stocks.add(stock);
        }
        stockRepository.saveAll(stocks);
    }

    private void seedStockMovements(List<Product> products) {
        List<StockMovement> movements = new ArrayList<>();
        for (int i = 0; i < products.size(); i++) {
            MovementType type = MovementType.values()[i % MovementType.values().length];

            StockMovement movement = new StockMovement();
            movement.setProduct(products.get(i));
            movement.setType(type);
            movement.setQuantity(5 + i);
            movement.setReason(switch (type) {
                case IN -> "Approvisionnement initial";
                case OUT -> "Vente au comptoir";
                case ADJUSTMENT -> "Inventaire mensuel";
            });
            movement.setCreatedAt(LocalDateTime.now().minusDays(TARGET_ROWS - i).withHour(9 + (i % 8)));
            movements.add(movement);
        }
        stockMovementRepository.saveAll(movements);
    }

    private void seedOrders(List<Customer> customers, List<Product> products) {
        for (int i = 0; i < TARGET_ROWS; i++) {
            Product product = products.get(i);
            int quantity = (i % 3) + 1;
            BigDecimal unitPrice = product.getPrice();
            BigDecimal subtotal = unitPrice.multiply(BigDecimal.valueOf(quantity));

            Order order = new Order();
            order.setOrderNumber(String.format("ORD-DEMO-%03d", i + 1));
            order.setCustomer(customers.get(i % customers.size()));
            order.setStatus(OrderStatus.values()[i % OrderStatus.values().length]);
            order.setCreatedAt(LocalDateTime.now().minusDays(TARGET_ROWS - 1 - i)
                    .withHour(9 + (i % 8)).withMinute((i * 7) % 60));
            order.setTotal(subtotal);

            OrderItem item = new OrderItem();
            item.setOrder(order);
            item.setProduct(product);
            item.setQuantity(quantity);
            item.setUnitPrice(unitPrice);
            item.setSubtotal(subtotal);
            order.getItems().add(item);

            orderRepository.save(order);
        }
    }

    private List<Conversation> seedConversations(List<Customer> customers, List<User> users) {
        List<User> agents = users.stream()
                .filter(user -> user.getRoles() != null && user.getRoles().stream()
                        .anyMatch(role -> role.getRole() == RoleName.ADMIN || role.getRole() == RoleName.SELLER))
                .toList();

        List<Conversation> conversations = new ArrayList<>();
        for (int i = 0; i < TARGET_ROWS; i++) {
            Conversation conversation = new Conversation();
            conversation.setCustomer(customers.get(i % customers.size()));
            conversation.setStatus(ConversationStatus.values()[i % ConversationStatus.values().length]);

            LocalDateTime createdAt = LocalDateTime.now()
                    .minusDays(TARGET_ROWS - 1 - i)
                    .withHour(8 + (i % 10))
                    .withMinute((i * 11) % 60);
            conversation.setCreatedAt(createdAt);
            conversation.setUpdatedAt(createdAt.plusMinutes(20 + i));

            if (conversation.getStatus() == ConversationStatus.HUMAN_ACTIVE && !agents.isEmpty()) {
                conversation.setAssignedAgent(agents.get(i % agents.size()));
            }
            conversations.add(conversation);
        }
        return conversationRepository.saveAll(conversations);
    }

    private void seedMessages(List<Conversation> conversations) {
        List<Message> messages = new ArrayList<>();
        for (Conversation conversation : conversations) {
            LocalDateTime start = conversation.getCreatedAt();

            messages.add(message(conversation, SenderType.CUSTOMER, MessageType.TEXT,
                    "Bonjour, je voudrais des informations sur vos produits.", start));

            if (conversation.getStatus() != ConversationStatus.WAITING_AGENT) {
                messages.add(message(conversation, SenderType.AI, MessageType.TEXT,
                        "Bonjour ! Je suis l'assistant de la boutique. Comment puis-je vous aider ?",
                        start.plusMinutes(1)));
            }

            switch (conversation.getStatus()) {
                case WAITING_AGENT -> messages.add(message(conversation, SenderType.CUSTOMER, MessageType.TEXT,
                        "Je souhaite parler a un vendeur, s'il vous plait.", start.plusMinutes(2)));
                case HUMAN_ACTIVE -> messages.add(message(conversation, SenderType.HUMAN, MessageType.TEXT,
                        "Bonjour, je prends le relais pour vous conseiller.",
                        start.plusMinutes(3), conversation.getAssignedAgent()));
                case CLOSED -> messages.add(message(conversation, SenderType.SYSTEM, MessageType.TEXT,
                        "Conversation cloturee.", start.plusMinutes(10)));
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
