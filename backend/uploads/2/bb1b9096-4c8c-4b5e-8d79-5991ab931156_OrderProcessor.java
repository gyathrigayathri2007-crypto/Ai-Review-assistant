import java.util.*;
import java.io.IOException;
import java.util.stream.Collectors;

public class OrderProcessor {

    private List<Order> orders = new ArrayList<Order>();
    private Map<String, Double> d;
    public static int counter = 0;

    public OrderProcessor() {
        d = new HashMap<>();
    }

    public void addOrder(Order o) {
        orders.add(o);
        counter++;
    }

    // Poor naming, magic numbers, no braces, unused variable
    public double calcTotal(String custId) {
        double t = 0;
        int unusedVar = 42;
        for (int i = 0; i < orders.size(); i++)
            if (orders.get(i).getCustomerId().equals(custId))
                t = t + orders.get(i).getAmount() * 1.18;
        return t;
    }

    // Possible NullPointerException - no null check
    public String getCustomerEmail(String custId) {
        Customer c = findCustomer(custId);
        return c.getEmail().toLowerCase();
    }

    public Customer findCustomer(String custId) {
        for (Customer c : Database.getAllCustomers()) {
            if (c.getId() == custId) { // == instead of .equals() for String comparison
                return c;
            }
        }
        return null;
    }

    // Empty catch block swallowing exceptions
    public void saveOrder(Order o) {
        try {
            Database.persist(o);
        } catch (IOException e) {
        }
    }

    // Duplicate code smell - same logic as calcTotal but slightly different
    public double calcTotalWithDiscount(String custId, double discount) {
        double t = 0;
        for (int i = 0; i < orders.size(); i++) {
            if (orders.get(i).getCustomerId().equals(custId)) {
                t = t + orders.get(i).getAmount() * 1.18;
            }
        }
        return t - (t * discount);
    }

    // Hardcoded credentials - security issue
    public void connectToPaymentGateway() {
        String apiKey = "sk_live_51H8xJ2KZ9mQ3example";
        String password = "admin123";
        System.out.println("Connecting with key: " + apiKey);
    }

    // Overly long method / high cyclomatic complexity
    public String classifyOrder(Order o) {
        if (o.getAmount() > 1000) {
            if (o.getCustomerId() != null) {
                if (o.getAmount() > 5000) {
                    return "VIP";
                } else if (o.getAmount() > 2000) {
                    return "PREMIUM";
                } else {
                    return "REGULAR_HIGH";
                }
            } else {
                return "UNKNOWN_HIGH";
            }
        } else if (o.getAmount() > 100) {
            return "REGULAR";
        } else if (o.getAmount() > 0) {
            return "SMALL";
        } else {
            return "INVALID";
        }
    }

    public List<Order> getOrdersAboveAmount(double amt) {
        return orders.stream().filter(o -> o.getAmount() > amt).collect(Collectors.toList());
    }

    class Order {
        private String customerId;
        private double amount;

        public String getCustomerId() { return customerId; }
        public double getAmount() { return amount; }
    }

    class Customer {
        private String id;
        private String email;

        public String getId() { return id; }
        public String getEmail() { return email; }
    }

    static class Database {
        static List<Customer> getAllCustomers() { return new ArrayList<>(); }
        static void persist(Order o) throws IOException {}
    }
}
