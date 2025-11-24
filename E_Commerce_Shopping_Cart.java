import java.io.Serializable;
import java.util.Collections;
import java.util.HashMap;
import java.util.InputMismatchException;
import java.util.Map;
import java.util.Optional;
import java.util.Scanner;
import java.util.stream.Collectors;

/**
 * ECommerceApp_Combined - A full functional multi-tier Shopping Cart Microservice
 * implementation in a single Java file for easy execution.
 *
 * This design includes:
 * 1. CartItem: The data model for individual products in the cart.
 * 2. ShoppingCart: The data model for the entire cart, keyed by User ID.
 * 3. ProductCatalog: A simulated external service for product data lookup.
 * 4. ShoppingCartRepository: Simulates the data access layer (DAO/Cache).
 * 5. ShoppingCartService: The business logic layer for cart operations.
 * 6. ECommerceApp_Combined: The Presentation Layer (CLI).
 */
public class E_Commerce_Shopping_Cart {

    // -------------------------------------------------------------------------
    // 1. Data Model Layer (Entities)
    // -------------------------------------------------------------------------

    /**
     * Represents a single product entry within a shopping cart.
     */
    static class CartItem implements Serializable {
        private final String productId;
        private final String name;
        private final double price;
        private int quantity;

        public CartItem(String productId, String name, double price, int quantity) {
            this.productId = productId;
            this.name = name;
            this.price = price;
            this.quantity = quantity;
        }

        public String getProductId() { return productId; }
        public String getName() { return name; }
        public double getPrice() { return price; }
        public int getQuantity() { return quantity; }

        public void setQuantity(int quantity) {
            this.quantity = quantity;
        }

        public double getSubtotal() {
            return price * quantity;
        }

        @Override
        public String toString() {
            return String.format("%-25s | Qty: %-4d | Price: $%.2f | Subtotal: $%.2f",
                    name, quantity, price, getSubtotal());
        }
    }

    /**
     * Represents the entire shopping cart entity, keyed by a user ID.
     */
    static class ShoppingCart implements Serializable {
        private final String userId;
        // Key: Product ID, Value: CartItem object
        private final Map<String, CartItem> items = new HashMap<>();

        public ShoppingCart(String userId) {
            this.userId = userId;
        }

        public String getUserId() { return userId; }
        public Map<String, CartItem> getItems() { return Collections.unmodifiableMap(items); }

        /**
         * Adds or updates an item in the cart.
         */
        public void updateItem(CartItem item) {
            items.put(item.getProductId(), item);
        }

        /**
         * Removes an item from the cart.
         */
        public void removeItem(String productId) {
            items.remove(productId);
        }

        /**
         * Calculates the total cost of all items currently in the cart.
         */
        public double calculateTotal() {
            return items.values().stream()
                    .mapToDouble(CartItem::getSubtotal)
                    .sum();
        }
    }

    // -------------------------------------------------------------------------
    // 2. Simulated External Service (Product Catalog)
    // -------------------------------------------------------------------------

    /**
     * ProductCatalog - Simulates an external microservice providing product data.
     */
    static class ProductCatalog {
        // Map<ProductId, Map<Key, Value>>
        private static final Map<String, Map<String, Object>> PRODUCTS = Map.of(
                "P101", Map.of("name", "Mug", "price", 15.99),
                "P102", Map.of("name", "T-Shirt", "price", 25.50),
                "P103", Map.of("name", "book", "price", 49.95),
                "P104", Map.of("name", "drink", "price", 35.00)
        );

        public Optional<Map<String, Object>> getProductDetails(String productId) {
            return Optional.ofNullable(PRODUCTS.get(productId));
        }

        public Map<String, Map<String, Object>> getAllProducts() {
            return PRODUCTS;
        }
    }


    // -------------------------------------------------------------------------
    // 3. Data Access Layer (Repository) - Simulates the Database/Cache
    // -------------------------------------------------------------------------

    /**
     * ShoppingCartRepository - Data Access Object (DAO) layer.
     * Manages the persistence of ShoppingCart objects, keyed by User ID.
     */
    static class ShoppingCartRepository {
        // Key: userId, Value: ShoppingCart object
        private final Map<String, ShoppingCart> cartStore = new HashMap<>();

        /**
         * Finds a cart by the user ID. Creates a new empty cart if none exists.
         */
        public ShoppingCart findByUserId(String userId) {
            // Using computeIfAbsent to ensure a cart always exists for a given user ID
            return cartStore.computeIfAbsent(userId, ShoppingCart::new);
        }

        /**
         * Saves or updates the entire shopping cart entity.
         */
        public void save(ShoppingCart cart) {
            cartStore.put(cart.getUserId(), cart);
            System.out.println("  [REPO] Cart saved for user: " + cart.getUserId());
        }

        /**
         * Removes a cart entirely (e.g., after checkout).
         */
        public void deleteByUserId(String userId) {
            cartStore.remove(userId);
            System.out.println("  [REPO] Cart deleted for user: " + userId);
        }
    }

    // -------------------------------------------------------------------------
    // 4. Business Logic Layer (Service) - Enforces Rules and Operations
    // -------------------------------------------------------------------------

    /**
     * ShoppingCartService - The Business Logic Layer.
     * Handles cart validation, item lookup, quantity management, and total calculation.
     */
    static class ShoppingCartService {

        private final ShoppingCartRepository repository;
        private final ProductCatalog catalog;

        private static final int MAX_QUANTITY = 100;

        public ShoppingCartService(ShoppingCartRepository repository, ProductCatalog catalog) {
            this.repository = repository;
            this.catalog = catalog;
        }

        /**
         * Retrieves the current cart for a user.
         */
        public ShoppingCart getCart(String userId) {
            return repository.findByUserId(userId);
        }

        /**
         * Adds a product to the cart or updates its quantity.
         */
        public boolean addItem(String userId, String productId, int quantityChange) {
            if (quantityChange <= 0) {
                System.err.println("[SERVICE] Quantity change must be positive.");
                return false;
            }

            // 1. Get Product Details (Simulated Microservice Call)
            Optional<Map<String, Object>> productOpt = catalog.getProductDetails(productId);
            if (productOpt.isEmpty()) {
                System.err.println("[SERVICE] Error: Product ID " + productId + " not found in catalog.");
                return false;
            }
            Map<String, Object> productDetails = productOpt.get();

            // 2. Get Cart
            ShoppingCart cart = repository.findByUserId(userId);

            // 3. Update or Create CartItem
            CartItem existingItem = cart.items.get(productId);
            int newQuantity = quantityChange;

            if (existingItem != null) {
                newQuantity += existingItem.getQuantity();
            }

            // Business Rule: Enforce max quantity limit
            if (newQuantity > MAX_QUANTITY) {
                System.err.println("[SERVICE] Item quantity cannot exceed " + MAX_QUANTITY + ". Not added.");
                return false;
            }

            // Create/Update the item object
            CartItem item;
            if (existingItem != null) {
                existingItem.setQuantity(newQuantity);
                item = existingItem;
            } else {
                item = new CartItem(
                        productId,
                        (String) productDetails.get("name"),
                        (double) productDetails.get("price"),
                        newQuantity
                );
            }

            // 4. Persist
            cart.updateItem(item);
            repository.save(cart);

            System.out.println("[SERVICE] Added " + quantityChange + "x " + item.getName() + " to cart.");
            return true;
        }

        /**
         * Removes a product entirely from the cart.
         */
        public boolean removeItem(String userId, String productId) {
            ShoppingCart cart = repository.findByUserId(userId);

            if (cart.items.containsKey(productId)) {
                cart.removeItem(productId);
                repository.save(cart);
                System.out.println("[SERVICE] Removed item " + productId + " from cart for user " + userId + ".");
                return true;
            }

            System.err.println("[SERVICE] Item " + productId + " not found in cart.");
            return false;
        }

        /**
         * Clears the entire cart after a successful transaction (simulated checkout).
         */
        public void clearCart(String userId) {
            repository.deleteByUserId(userId);
            System.out.println("[SERVICE] Checkout successful. Cart cleared for user " + userId + ".");
        }
    }

    // -------------------------------------------------------------------------
    // 5. Presentation Layer (CLI) - Main Application Logic
    // -------------------------------------------------------------------------

    private final ShoppingCartService cartService;
    private final ProductCatalog catalog;
    private final Scanner scanner;
    private String currentUserId = "USER_1234"; // Mock logged-in user ID

    public E_Commerce_Shopping_Cart(ShoppingCartService cartService, ProductCatalog catalog) {
        this.cartService = cartService;
        this.catalog = catalog;
        this.scanner = new Scanner(System.in);
    }

    public void start() {
        System.out.println("--- E-Commerce Shopping Cart Microservice CLI ---");
        System.out.println("Current User ID: " + currentUserId);

        while (true) {
            showMainMenu();
            try {
                int choice = scanner.nextInt();
                scanner.nextLine();

                switch (choice) {
                    case 1:
                        handleViewProducts();
                        break;
                    case 2:
                        handleAddOrUpdateItem();
                        break;
                    case 3:
                        handleViewCart();
                        break;
                    case 4:
                        handleRemoveItem();
                        break;
                    case 5:
                        handleCheckout();
                        return; // Exit after checkout
                    case 6:
                        System.out.println("\nExiting service. Goodbye!");
                        scanner.close();
                        return;
                    default:
                        System.err.println("Invalid choice. Please enter 1-6.");
                }
            } catch (InputMismatchException e) {
                System.err.println("Invalid input. Please enter a number.");
                scanner.nextLine();
            }
        }
    }

    private void showMainMenu() {
        System.out.println("\n--- Main Cart Menu ---");
        System.out.println("1. View Available Products");
        System.out.println("2. Add/Update Item to Cart");
        System.out.println("3. View Cart and Total");
        System.out.println("4. Remove Item from Cart");
        System.out.println("5. Checkout (Clear Cart and Exit)");
        System.out.println("6. Exit Application");
        System.out.print("Enter your choice: ");
    }

    private void handleViewProducts() {
        System.out.println("\n--- Available Products (Simulated Catalog) ---");
        System.out.printf("%-10s %-25s %s\n", "ID", "NAME", "PRICE");
        System.out.println("---------------------------------------------------------");

        catalog.getAllProducts().forEach((id, details) -> {
            System.out.printf("%-10s %-25s Rs%.2f\n",
                    id,
                    details.get("name"),
                    details.get("price"));
        });
    }

    private void handleAddOrUpdateItem() {
        System.out.print("Enter Product ID to add (e.g., P101): ");
        String productId = scanner.nextLine().trim();

        System.out.print("Enter Quantity (1 or more): ");
        try {
            int quantity = scanner.nextInt();
            scanner.nextLine();

            cartService.addItem(currentUserId, productId.toUpperCase(), quantity);
        } catch (InputMismatchException e) {
            System.err.println("Invalid quantity entered.");
            scanner.nextLine();
        }
    }

    private void handleViewCart() {
        ShoppingCart cart = cartService.getCart(currentUserId);

        System.out.println("\n--- Shopping Cart for User " + currentUserId + " ---");
        if (cart.getItems().isEmpty()) {
            System.out.println("Your cart is empty.");
            return;
        }

        System.out.printf("%-25s | %-8s | %-10s | %s\n", "PRODUCT NAME", "QUANTITY", "PRICE/UNIT", "SUBTOTAL");
        System.out.println("--------------------------------------------------------------------------");

        cart.getItems().values().stream()
                .sorted((a, b) -> a.getName().compareTo(b.getName()))
                .forEach(item -> System.out.println(item.toString()));

        System.out.println("--------------------------------------------------------------------------");
        System.out.printf("CART TOTAL (VAT/Tax Excl.): Rs%.2f\n", cart.calculateTotal());
    }

    private void handleRemoveItem() {
        System.out.print("Enter Product ID to remove completely: ");
        String productId = scanner.nextLine().trim();

        cartService.removeItem(currentUserId, productId.toUpperCase());
    }

    private void handleCheckout() {
        ShoppingCart cart = cartService.getCart(currentUserId);

        if (cart.getItems().isEmpty()) {
            System.out.println("\nCannot checkout: Your cart is empty.");
            return;
        }

        handleViewCart(); // Show final cart before checkout
        System.out.println("\nCONFIRMATION: Your final total is Rs" + String.format("%.2f", cart.calculateTotal()));
        System.out.print("Proceed with payment? (yes/no): ");
        String confirmation = scanner.nextLine().trim().toLowerCase();

        if (confirmation.equals("yes")) {
            // Simulate payment processing
            System.out.println("\n*** Payment Processed Successfully! ***");
            // Clear the cart via the service layer
            cartService.clearCart(currentUserId);
            System.out.println("Thank you for your purchase!");
        } else {
            System.out.println("Checkout cancelled. Returning to main menu.");
        }
    }

    public static void main(String[] args) {
        // --- Dependency Injection and Tier Instantiation ---

        // 1. External Services (Simulated)
        ProductCatalog catalog = new ProductCatalog();

        // 2. Data Layer (Repository)
        ShoppingCartRepository repository = new ShoppingCartRepository();

        // 3. Business Logic Layer (Service) depends on Repository and Catalog
        ShoppingCartService cartService = new ShoppingCartService(repository, catalog);

        // 4. Presentation Layer (App) depends on Service and Catalog
        E_Commerce_Shopping_Cart app = new E_Commerce_Shopping_Cart(cartService, catalog);

        app.start();
    }
}