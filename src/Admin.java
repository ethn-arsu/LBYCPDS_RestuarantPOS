import java.time.LocalDateTime;
import java.util.Scanner;

public class Admin {

    private static final int CONSOLE_WIDTH = 120;
    private static final int CONTENT_WIDTH = 60;

    private static String padding() {
        return " ".repeat((CONSOLE_WIDTH - CONTENT_WIDTH) / 2);
    }

    private static void printLine(String text) {
        System.out.println(padding() + text);
    }

    private static void printCentered(String text) {
        int spaces = Math.max(0,
                (CONTENT_WIDTH - text.length()) / 2);

        System.out.println(padding() + " ".repeat(spaces) + text);
    }

    private static void clearConsole() {
        System.out.print("\033[H\033[2J\033[3J");
        System.out.flush();
    }

    // Verify administrator credentials
    public boolean adminLogin(Scanner input) {

        String envUser = System.getenv("PMK_ADMIN_USER");
        String envPass = System.getenv("PMK_ADMIN_PASS");

        String adminUser = (envUser != null && !envUser.isEmpty()) ? envUser : "admin";
        String adminPass = (envPass != null && !envPass.isEmpty()) ? envPass : "admin123";

        clearConsole();

        printLine("=".repeat(CONTENT_WIDTH));
        printCentered("ADMIN LOGIN");
        printLine("=".repeat(CONTENT_WIDTH));
        System.out.println();

        if (adminUser == null || adminPass == null || adminUser.isEmpty() || adminPass.isEmpty()) {
            printLine("Admin credentials are not configured.");
            return false;
        }

        printLine("Enter administrator credentials.");
        System.out.println();

        System.out.print(padding() + "Username: ");
        String username = input.nextLine().trim();

        System.out.print(padding() + "Password: ");
        String password = input.nextLine();

        if (adminUser.equals(username) && adminPass.equals(password)) {

            printCentered("Admin login successful!");
            return true;
        }

        printLine("Invalid username or password.");
        return false;
    }

    // Display admin menu
    public void displayAdminMenu(Scanner input, OrderQueue orderQueue,
                                 Reports reports, Menu menu,
                                 TransactionList transactions, Algorithm algorithm) {

        while (true) {
            clearConsole();

            printLine("=".repeat(CONTENT_WIDTH));
            printCentered("ADMIN DASHBOARD");
            printLine("=".repeat(CONTENT_WIDTH));

            System.out.println();
            printLine("[1] View Pending Orders (Queue: " + orderQueue.getSize() + ")");
            printLine("[2] Process Next Order");
            printLine("[3] View and Manage Inventory");
            printLine("[4] View and Manage Transaction Records");
            printLine("[5] View Sales Report");
            printLine("[6] Logout");

            System.out.println();
            System.out.print(padding() + "Select option: ");

            String choice = input.nextLine().trim();

            switch (choice) {
                case "1": {
                    clearConsole();
                    monitorQueue(orderQueue);
                    break;
                }
                case "2": {
                    clearConsole();
                    processOrders(orderQueue, transactions, menu, input, reports);
                    break;
                }
                case "3": {
                    manageInventory(menu, algorithm, input, reports, orderQueue);
                    continue;
                }
                case "4": {
                    manageTransactions(transactions, input);
                    continue;
                }
                case "5": {
                    clearConsole();
                    reports.displayReportsMenu(input, menu, transactions);
                    continue;
                }
                case "6": {
                    System.out.println();
                    printCentered("Admin logged out successfully...");
                    System.out.println();
                    System.out.print(padding() + "Press Enter to return to Main Menu...");
                    input.nextLine();
                    return;
                }
                default: {
                    printLine("Invalid option. Please try again.");
                }
            }

            System.out.println();
            System.out.print(padding() + "Press Enter to continue...");
            input.nextLine();

        }
    }

    public void displayAdminMenu(Scanner scanner, OrderQueue orderQueue) {
        displayAdminMenu(scanner, orderQueue, new Reports(), new Menu(), new TransactionList(), new Algorithm());
    }


    // Monitor customer order queue
    public void monitorQueue(OrderQueue orderQueue) {
        orderQueue.displayQueue();
    }

    // Compatibility overload for callers without a session report tracker.
    public void processOrders(OrderQueue orderQueue, TransactionList transactions, Menu menu, Scanner input) {
        processOrders(orderQueue, transactions, menu, input, null);
    }

    // Process customer orders using FIFO
    public void processOrders(OrderQueue orderQueue, TransactionList transactions, Menu menu,
                              Scanner input, Reports reports) {
        String border = "=".repeat(CONTENT_WIDTH);
        printLine(border);
        printCentered("PROCESS NEXT ORDER");
        printLine(border);
        System.out.println();

        if(orderQueue.isEmpty()){
            printCentered("No pending orders in the queue.");
            System.out.println();
            printLine(border);
            return;
        }
        Order nextOrder = orderQueue.peek();
        String custName = (nextOrder.customer!=null)? nextOrder.customer.getName(): "Guest";

        printLine("Next Order in queue (FIFO): ");
        printLine("Order ID: " + nextOrder.orderID);
        printLine("Customer: " + custName);
        printLine(String.format("Total:        PHP %.2f", nextOrder.totalAmount));
        System.out.println();

        for(int i = 0; i < nextOrder.itemCount; i++){
            int itemIndex = nextOrder.selectedItems[i];
            if(itemIndex != -1){
                printLine(String.format("  - %-34s x%02d (Stock: %d)",
                        menu.foodNames[itemIndex], nextOrder.quantities[i], menu.stocks[itemIndex]));
            }
        }

        System.out.println();
        System.out.print(padding() + "Complete this order and record receipt? (Y/N): ");
        String choice = input.nextLine().trim();
        if(choice.equalsIgnoreCase("Y") || choice.equalsIgnoreCase("YES")) {
            nextOrder.finalizeOrder();

            if (menu.saveInventory()){
                Order processed = orderQueue.dequeue();

                processed.completedAt = LocalDateTime.now();
                processed.status = "COMPLETED";

                transactions.addTransaction(processed);
                transactions.saveReceiptToCSV(processed);

                if (reports != null) {
                    for (int i = 0; i < processed.itemCount; i++) {
                        int itemIndex = processed.selectedItems[i];
                        if (itemIndex != -1 && processed.quantities[i] > 0) {
                            reports.recordInventoryAdjustment(menu.foodNames[itemIndex],
                                    -processed.quantities[i]);
                        }
                    }
                }

                System.out.println();
                printCentered("Order #" + processed.orderID + " processed!");
                printLine("Inventory updated & receipt saved to CSV.");

            }else {
                for (int i = 0; i < nextOrder.itemCount; i++) {
                    int itemIndex = nextOrder.selectedItems[i];
                    if (itemIndex != -1) {
                        menu.stocks[itemIndex] += nextOrder.quantities[i];
                    }
                }

                printLine("Unable to save inventory. Order was not processed.");
                printLine("Order remains at front of the queue.");
            }

        }else {
            System.out.println();
            printLine("Order remains at front of the queue");
        }
    }

    // Compatibility overload for callers without an inventory movement tracker.
    public void manageInventory(Menu menu, Algorithm algorithm, Scanner input) {
        manageInventory(menu, algorithm, input, null, null);
    }

    public void manageInventory(Menu menu, Algorithm algorithm, Scanner input, Reports reports) {
        manageInventory(menu, algorithm, input, reports, null);
    }

    // Manage inventory of restaurant
    public void manageInventory(Menu menu, Algorithm algorithm, Scanner input, Reports reports, OrderQueue orderQueue) {

        while (true) {
            clearConsole();

            printLine("=".repeat(CONTENT_WIDTH));
            printCentered("INVENTORY MANAGEMENT");
            printLine("=".repeat(CONTENT_WIDTH));

            System.out.println();

            printLine("[1] View Inventory");
            printLine("[2] Search Inventory Item");
            printLine("[3] Restock Item");
            printLine("[4] Add Product");
            printLine("[5] Edit Product");
            printLine("[6] Delete Product");
            printLine("[7] Back to Admin Dashboard");
            System.out.println();
            System.out.print(padding() + "Select option: ");
            String choice = input.nextLine().trim();

            switch (choice) {
                case "1":
                {
                    viewInventory(menu, algorithm, input);
                    break;
                }
                case "2":
                {
                    searchInventory(menu, algorithm, input);
                    break;
                }
                case "3":
                {
                    updateInventory(menu, algorithm, input, reports);
                    break;
                }
                case "4":
                {
                    addProduct(menu, algorithm, input, reports);
                    break;
                }
                case "5":
                {
                    editProduct(menu, algorithm, input, reports);
                    break;
                }
                case "6":
                {
                    deleteProduct(menu, input, orderQueue);
                    break;
                }
                case "7":
                {
                    return;
                }
                default:
                {
                    printLine("Invalid option.");
                }
            }

            System.out.println();
            System.out.print(padding() + "Press Enter to continue...");
            input.nextLine();
        }
    }

    // Inventory browsing menu: show all inventory or filter by category.
    private void viewInventory(Menu menu, Algorithm algorithm, Scanner input) {

        while (true) {
            clearConsole();

            printLine("=".repeat(CONTENT_WIDTH));
            printCentered("VIEW INVENTORY");
            printLine("=".repeat(CONTENT_WIDTH));
            System.out.println();

            printLine("[1] Show All Inventory");
            printLine("[2] Show by Category");
            printLine("[3] Back to Inventory Management");
            System.out.println();
            System.out.print(padding() + "Select option: ");

            String choice = input.nextLine().trim();

            switch (choice) {
                case "1":
                    showInventoryWithSort(menu, algorithm, input, null);
                    break;
                case "2": {
                    clearConsole();
                    printLine("=".repeat(CONTENT_WIDTH));
                    printCentered("SELECT INVENTORY CATEGORY");
                    printLine("=".repeat(CONTENT_WIDTH));
                    System.out.println();

                    String category = selectCategory(input);

                    if (category != null) {
                        showInventoryWithSort(menu, algorithm, input, category);
                    } else {
                        printLine("Invalid category selection.");
                        System.out.print(padding() + "Press Enter to continue...");
                        input.nextLine();
                    }
                    break;
                }
                case "3":
                    return;
                default:
                    printLine("Invalid option.");
                    System.out.print(padding() + "Press Enter to continue...");
                    input.nextLine();
            }
        }
    }

    // Display the selected inventory and offer the available sorting options.
    private void showInventoryWithSort(Menu menu, Algorithm algorithm,
                                       Scanner input, String category) {

        int[] indexes = algorithm.getInventoryIndexes(menu, category);

        while (true) {
            clearConsole();
            displayInventory(menu, indexes, category);

            System.out.println();
            printLine("[A] Sort by Name");
            printLine("[B] Sort by Stock (Lowest First)");
            printLine("[C] Sort by Item Number");
            printLine("[X] Back");
            System.out.println();
            System.out.print(padding() + "Select sorting option: ");

            String choice = input.nextLine().trim().toUpperCase();

            switch (choice) {
                case "A":
                    printLine("Coming soon");
                    System.out.print(padding() + "Press Enter to continue...");
                    input.nextLine();
                    break;
                case "B":
                    indexes = algorithm.sortInventoryByStock(menu, category);
                    break;
                case "C":
                    printLine("Coming soon");
                    System.out.print(padding() + "Press Enter to continue...");
                    input.nextLine();
                    break;
                case "X":
                    return;
                default:
                    printLine("Invalid sorting option.");
                    System.out.print(padding() + "Press Enter to continue...");
                    input.nextLine();
            }
        }
    }

    // Display inventory in the order supplied by the sorting method.
    // The displayed item number remains its original menu item number.
    private void displayInventory(Menu menu, int[] indexes, String category) {

        String border = "=".repeat(CONTENT_WIDTH);
        String separator = "-".repeat(CONTENT_WIDTH);

        printLine(border);
        printCentered(category == null ? "CURRENT INVENTORY" : category + " INVENTORY");
        printLine(border);
        System.out.println();

        printLine(String.format("%-4s %-24s %-10s %10s %6s", "No.", "Item Name", "Category", "Price", "Stock"));
        printLine(separator);

        if (indexes.length == 0) {
            printLine("No inventory items found.");
        } else {
            for (int itemIndex : indexes) {
                printLine(String.format("%-4d %-24s %-10s %10.2f %6d",
                        itemIndex + 1,
                        menu.foodNames[itemIndex],
                        menu.categories[itemIndex],
                        menu.prices[itemIndex],
                        menu.stocks[itemIndex]));
            }
        }
        printLine(separator);
    }

    private String selectCategory(Scanner input) {
        printLine("Categories: [A] CHICKEN  [B] BURGERS  [C] MEALS");
        printLine("            [D] SIDES    [E] DESSERTS [F] DRINKS");
        System.out.print(padding() + "Select category (A-F): ");
        String catInput = input.nextLine().trim().toUpperCase();
        return switch (catInput) {
            case "A", "CHICKEN" -> "CHICKEN";
            case "B", "BURGERS" -> "BURGERS";
            case "C", "MEALS" -> "MEALS";
            case "D", "SIDES" -> "SIDES";
            case "E", "DESSERTS" -> "DESSERTS";
            case "F", "DRINKS" -> "DRINKS";
            default -> null;
        };
    }

    public void addProduct(Menu menu, Algorithm algorithm, Scanner input, Reports reports) {
        clearConsole();
        printLine("=".repeat(CONTENT_WIDTH));
        printCentered("ADD NEW PRODUCT");
        printLine("=".repeat(CONTENT_WIDTH));
        System.out.println();

        System.out.print(padding() + "Enter product name: ");
        String productName = input.nextLine().trim();
        if(productName.isEmpty() || productName.contains(",")){
            printLine("Invalid product name.");
            return;
        }
        if(algorithm.linearSearch(menu, productName) != -1){
            printLine("A product with the name " + productName + " already exists.");
            return;
        }
        String category = selectCategory(input);
        if (category == null) {
            printLine("Invalid category selection.");
            return;
        }
        System.out.print(padding() +"Enter product price (PHP): ");
        double price;
        try {
            price = Double.parseDouble(input.nextLine().trim());
        }catch (NumberFormatException e){
            printLine("Invalid product price.");
            return;
        }
        if(price <=0){
            printLine("Price must be greater than zero.");
            return;
        }
        System.out.print(padding() + "Enter initial stock: ");
        int stock;
        try {
            stock = Integer.parseInt(input.nextLine().trim());
        } catch (NumberFormatException e) {
            printLine("Invalid stock quantity.");
            return;
        }
        if (stock < 0) {
            printLine("Stock cannot be negative.");
            return;
        }

        if (menu.addProduct(productName, category, price, stock)) {
            if (reports != null && stock > 0) {
                reports.recordInventoryAdjustment(productName, stock);
            }
            System.out.println();
            printLine("Product added and saved to inventory.csv!");
        } else {
            printLine("Failed to save new product.");
        }
    }
    public void editProduct(Menu menu, Algorithm algorithm, Scanner input, Reports reports) {
        clearConsole();
        displayInventory(menu);
        System.out.println();

        System.out.print(padding() + "Enter product number to edit (0 to cancel): ");
        int itemNumber;
        try {
            itemNumber = Integer.parseInt(input.nextLine().trim());
        }catch (NumberFormatException e){
            printLine("Invalid product number.");
            return;
        }
        if(itemNumber ==0) return;
        if(itemNumber < 1 || itemNumber>menu.foodNames.length) {
            printLine("Product number out of range.");
            return;
        }

        int index = itemNumber - 1;
        String currentName = menu.foodNames[index];
        String currentCategory = menu.categories[index];
        double currentPrice = menu.prices[index];
        int currentStock = menu.stocks[index];

        System.out.println();
        printLine("Press Enter to keep the current value.");
        System.out.print(padding() + "New name [" + currentName + "]: ");
        String newName = input.nextLine().trim();
        if (newName.isEmpty()) {
            newName = currentName;
        } else {
            if (newName.contains(",")) {
                printLine("Product name cannot contain commas.");
                return;
            }
            int existing = algorithm.linearSearch(menu, newName);
            if (existing != -1 && existing != index) {
                printLine("Another product already uses that name.");
                return;
            }
        }

        printLine("Current category: " + currentCategory);
        System.out.print(padding() + "Change category? (Y/N): ");
        String newCategory = currentCategory;
        if (input.nextLine().trim().equalsIgnoreCase("Y")) {
            String picked = selectCategory(input);
            if (picked == null) {
                printLine("Invalid category selection.");
                return;
            }
            newCategory = picked;
        }

        System.out.print(padding() + String.format("New price [%.2f]: ", currentPrice));
        String priceStr = input.nextLine().trim();
        double newPrice = currentPrice;
        if (!priceStr.isEmpty()) {
            try {
                newPrice = Double.parseDouble(priceStr);
                if (newPrice <= 0) {
                    printLine("Price must be greater than zero.");
                    return;
                }
            } catch (NumberFormatException e) {
                printLine("Invalid price.");
                return;
            }
        }

        System.out.print(padding() + "New stock [" + currentStock + "]: ");
        String stockStr = input.nextLine().trim();
        int newStock = currentStock;
        if (!stockStr.isEmpty()) {
            try {
                newStock = Integer.parseInt(stockStr);
                if (newStock < 0) {
                    printLine("Stock cannot be negative.");
                    return;
                }
            }catch (NumberFormatException e){
                printLine("Invalid stock number.");
                return;
            }
        }
        if(menu.editProduct(index, newName, newCategory, newPrice, newStock)) {
            if(reports!= null && newStock != currentStock) {
                reports.recordInventoryAdjustment(newName, newStock - currentStock);
            }
            System.out.println();
            printLine("Product edited and saved successfully!");
        }else{
            printLine("Failed to update product.");
        }
    }

    public void deleteProduct(Menu menu, Scanner input, OrderQueue orderQueue){
        clearConsole();
        displayInventory(menu);
        System.out.println();

        if(menu.foodNames.length <=1){
            printLine("Cannot delete the last remaining menu item.");
            return;
        }
        System.out.print(padding() + "Enter product number to remove (0 to cancel): ");
        int itemNumber;
        try {
            itemNumber = Integer.parseInt(input.nextLine().trim());
        }catch (NumberFormatException e){
            printLine("Invalid product number.");
            return;
        }
        if(itemNumber ==0) return;
        if(itemNumber < 1 || itemNumber>menu.foodNames.length) {
            printLine("Product number out of range.");
            return;
        }

        int index = itemNumber - 1;
        if (orderQueue != null && orderQueue.getReservedQuantity(index) > 0) {
            printLine("Cannot delete: this item has pending orders in the queue.");
            return;
        }

        String targetName = menu.foodNames[index];
        System.out.print(padding() + "Confirm delete '" + targetName + "'? (Y/N): ");
        if (!input.nextLine().trim().equalsIgnoreCase("Y")) {
            printLine("Deletion cancelled.");
            return;
        }

        if(menu.deleteProduct(index)){
            if(orderQueue!=null){
                orderQueue.adjustIndicesAfterDeletion(index);
            }
            System.out.println();
            printLine("Product '" + targetName +"' deleted and inventory.csv updated.");
        }else{
            printLine("Failed to delete product.");
        }
    }
    // Compatibility overload for callers without an inventory movement tracker.
    public void updateInventory(Menu menu, Algorithm algorithm, Scanner input) {
        updateInventory(menu, algorithm, input, null);
    }

    // Update inventory stocks
    public void updateInventory(Menu menu, Algorithm algorithm, Scanner input, Reports reports) {
        clearConsole();

        printLine("=".repeat(CONTENT_WIDTH));
        printCentered("RESTOCK INVENTORY");
        printLine("=".repeat(CONTENT_WIDTH));
        System.out.println();

        System.out.print(padding() + "Enter exact item name: ");
        String itemName = input.nextLine().trim();

        int itemIndex = algorithm.linearSearch(menu, itemName);
        if (itemIndex == -1) {
            printLine("Item not found.");
            return;
        }

        printLine("Item Name: " + menu.foodNames[itemIndex]);
        printLine("Current Stock: " + menu.stocks[itemIndex]);
        System.out.println();

        System.out.print(padding() + "Enter quantity to add: ");
        String quantityInput = input.nextLine().trim();

        int quantity;
        try {
            quantity = Integer.parseInt(quantityInput);
        }

        catch (NumberFormatException e) {
            printLine("Invalid quantity.");
            return;
        }

        if (quantity <= 0) {
            printLine("Quantity must be greater than zero.");
            return;
        }

        int oldStock = menu.stocks[itemIndex];
        if (quantity > Integer.MAX_VALUE - oldStock) {
            printLine("Stock quantity is too large.");
            return;
        }

        menu.stocks[itemIndex] = oldStock + quantity;
        if (menu.saveInventory()) {

            if (reports != null) {
                reports.recordInventoryAdjustment(menu.foodNames[itemIndex], quantity);
            }
            printLine("Inventory updated and saved successfully.");
            printLine("New Stock: " + menu.stocks[itemIndex]);

        }

        else {

            menu.stocks[itemIndex] = oldStock;
            printLine("Unable to save inventory. Update cancelled.");
        }
    }

    // Display inventory information
    public void displayInventory(Menu menu) {
        String border = "=".repeat(CONTENT_WIDTH);
        String separator = "-".repeat(CONTENT_WIDTH);

        printLine(border);
        printCentered("CURRENT INVENTORY");
        printLine(border);
        System.out.println();

        printLine(String.format("%-4s %-24s %-10s %10s %6s", "No.", "Item Name", "Category", "Price", "Stock"));
        printLine(separator);

        for (int i = 0; i < menu.foodNames.length; i++) {
            printLine(String.format("%-4d %-24s %-10s %10.2f %6d",
                    i + 1, menu.foodNames[i], menu.categories[i], menu.prices[i], menu.stocks[i]));
        }
        printLine(separator);
    }

    // Search for an inventory item
    public void searchInventory(Menu menu, Algorithm algorithm, Scanner input) {

        clearConsole();

        printLine("=".repeat(CONTENT_WIDTH));
        printCentered("SEARCH INVENTORY");
        printLine("=".repeat(CONTENT_WIDTH));
        System.out.println();

        System.out.print(padding() + "Enter exact item name: ");
        String itemName = input.nextLine().trim();

        int itemIndex = algorithm.linearSearch(menu, itemName);

        if (itemIndex == -1) {

            printLine("Item not found.");

        } else {

            printLine("Item Name: " + menu.foodNames[itemIndex]);
            printLine("Category: " + menu.categories[itemIndex]);
            printLine("Available Stock: " + menu.stocks[itemIndex]);
        }
    }

    public void manageTransactions(TransactionList transactionList, Scanner input) {
        while(true){
            clearConsole();
            transactionList.displayTransactions();
            System.out.println();
            printLine("[1] Remove a Transaction by Order ID");
            printLine("[2] Remove Oldest Transaction");
            printLine("[3] Back to Admin Dashboard");
            System.out.println();
            System.out.print(padding() + "Select option: ");
            String choice = input.nextLine().trim();
            switch (choice) {
                case "1": {
                    if(transactionList.isEmpty()){
                        printLine("No transaction records to remove.");
                    }else {
                        System.out.print(padding() + "Enter Order ID to remove: ");
                        String idStr = input.nextLine().trim();
                        try {
                            int orderId = Integer.parseInt(idStr);
                            Order removed = transactionList.removeIdTransaction(orderId);
                            if(removed !=null){
                                printLine("Transaction #" + orderId + " removed.");
                            }else{
                                printLine("Transaction #" + orderId + " not found.");
                            }
                        }catch(NumberFormatException e){
                            printLine("Invalid Order ID.");
                        }
                    }
                    break;
                }
                case "2": {
                    Order removed = transactionList.removeTransaction();
                    if(removed !=null){
                        printLine("Removed oldest transaction (#" + removed.orderID + ").");
                    }else{
                        printLine("No transaction records to remove.");
                    }
                    break;
                }
                case "3": {
                    return;
                }
                default: {
                    printLine("Invalid option. Please try again.");
                }
            }
            System.out.println();
            System.out.print(padding() + "Press Enter to continue...");
            input.nextLine();
        }
    }
}