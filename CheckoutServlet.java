package ecommerce;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.sql.*;
import java.util.*;

/**
 * GET  /checkout          -> show checkout form (address + payment) with computed total
 * POST /checkout?action=place -> validate and place the order; insert orders + order_items
 *
 * NOTE: This servlet expects the following columns in `orders`:
 *   recipient_name, phone, address1, address2, city, state, pincode,
 *   payment_method (VARCHAR/ENUM), payment_status (VARCHAR/ENUM)
 * If you haven't added them yet, use the ALTER TABLE from my previous message.
 */
@WebServlet("/checkout")
public class CheckoutServlet extends HttpServlet {

    @SuppressWarnings("unchecked")
    private List<Map<String,String>> getCart(HttpSession session){
        Object o = session.getAttribute("cart");
        return (o instanceof List) ? (List<Map<String,String>>) o : Collections.emptyList();
    }

    private double calcTotal(List<Map<String,String>> cart){
        double t = 0.0;
        for (Map<String,String> line : cart) {
            try {
                double price = Double.parseDouble(line.getOrDefault("price","0"));
                int qty = Integer.parseInt(line.getOrDefault("qty","1"));
                t += price * qty;
            } catch (NumberFormatException ignore) {}
        }
        return t;
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse res)
            throws ServletException, IOException {

        HttpSession session = req.getSession(false);
        if (session == null || session.getAttribute("userId") == null) {
            res.sendRedirect(req.getContextPath() + "/login.jsp");
            return;
        }

        List<Map<String,String>> cart = getCart(session);
        if (cart.isEmpty()) {
            res.sendRedirect(req.getContextPath() + "/checkout?error=empty");
            return;
        }

        double total = calcTotal(cart);
        req.setAttribute("itemsTotal", String.format("%.2f", total));
        req.getRequestDispatcher("/checkout.jsp").forward(req, res);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse res)
            throws ServletException, IOException {

        String action = req.getParameter("action");
        if (!"place".equals(action)) {
            res.sendRedirect(req.getContextPath() + "/checkout");
            return;
        }

        HttpSession session = req.getSession(false);
        if (session == null || session.getAttribute("userId") == null) {
            res.sendRedirect(req.getContextPath() + "/login.jsp");
            return;
        }
        int userId = (int) session.getAttribute("userId");

        List<Map<String,String>> cart = getCart(session);
        if (cart.isEmpty()) {
            res.sendRedirect(req.getContextPath() + "/checkout?error=empty");
            return;
        }

        // Read form fields
        req.setCharacterEncoding("UTF-8");
        String name    = n(req.getParameter("recipient_name"));
        String phone   = n(req.getParameter("phone"));
        String addr1   = n(req.getParameter("address1"));
        String addr2   = n(req.getParameter("address2"));
        String city    = n(req.getParameter("city"));
        String state   = n(req.getParameter("state"));
        String pincode = n(req.getParameter("pincode"));
        String method  = n(req.getParameter("payment_method")); // COD / UPI / CARD

        if (name.isBlank() || phone.isBlank() || addr1.isBlank() ||
            city.isBlank() || state.isBlank() || pincode.isBlank() || method.isBlank()) {
            res.sendRedirect(req.getContextPath() + "/checkout");
            return;
        }

        double total = calcTotal(cart);
        // demo behavior: COD -> Pending, UPI/CARD -> Paid
        String paymentStatus = "COD".equalsIgnoreCase(method) ? "Pending" : "Paid";

        try (Connection con = DBConnection.getConnection()) {
            con.setAutoCommit(false);

            // Insert into orders
            String insertOrder =
                "INSERT INTO orders (user_id, total, status, " +
                "recipient_name, phone, address1, address2, city, state, pincode, " +
                "payment_method, payment_status) " +
                "VALUES (?, ?, 'Processing', ?, ?, ?, ?, ?, ?, ?, ?, ?)";
            int orderId;

            try (PreparedStatement ps = con.prepareStatement(insertOrder, Statement.RETURN_GENERATED_KEYS)) {
                ps.setInt(1, userId);
                ps.setDouble(2, total);
                ps.setString(3, name);
                ps.setString(4, phone);
                ps.setString(5, addr1);
                ps.setString(6, addr2);
                ps.setString(7, city);
                ps.setString(8, state);
                ps.setString(9, pincode);
                ps.setString(10, method);
                ps.setString(11, paymentStatus);
                ps.executeUpdate();

                try (ResultSet gk = ps.getGeneratedKeys()) {
                    gk.next();
                    orderId = gk.getInt(1);
                }
            }

            // Insert order items
            String insertItem =
                "INSERT INTO order_items (order_id, product_id, product_name, quantity, price_each) " +
                "VALUES (?, ?, ?, ?, ?)";
            try (PreparedStatement ps = con.prepareStatement(insertItem)) {
                for (Map<String,String> line : cart) {
                    // Robust productId handling (legacy carts may lack it)
                    int productId = safeProductId(con, line);

                    int qty = 1;
                    try { qty = Integer.parseInt(line.getOrDefault("qty","1")); } catch (NumberFormatException ignore) {}
                    double price = 0.0;
                    try { price = Double.parseDouble(line.getOrDefault("price","0")); } catch (NumberFormatException ignore) {}

                    ps.setInt(1, orderId);
                    ps.setInt(2, productId);                       // can be 0 if not resolved
                    ps.setString(3, line.getOrDefault("name",""));  // snapshot name
                    ps.setInt(4, qty);
                    ps.setDouble(5, price);
                    ps.addBatch();
                }
                ps.executeBatch();
            }

            con.commit();

            // Clear cart and go to success page
            session.setAttribute("cart", new ArrayList<Map<String,String>>());
            res.sendRedirect(req.getContextPath() + "/checkout-success.jsp");
        } catch (Exception e) {
            e.printStackTrace();
            throw new ServletException(e);
        }
    }

    /** Avoid NPEs; return empty string if null. */
    private static String n(String s) { return (s == null) ? "" : s.trim(); }

    /**
     * Safely find productId for a cart line:
     * 1) try parse from "productId"
     * 2) fallback: resolve by product name
     * 3) else return 0 (schema should allow it)
     */
    private int safeProductId(Connection con, Map<String,String> line) {
        String pidStr = line.get("productId");
        if (pidStr != null && !pidStr.isBlank()) {
            try { return Integer.parseInt(pidStr); } catch (NumberFormatException ignore) {}
        }
        // legacy cart: resolve by name
        String name = line.get("name");
        if (name != null && !name.isBlank()) {
            try (PreparedStatement find = con.prepareStatement(
                    "SELECT id FROM products WHERE name=? LIMIT 1")) {
                find.setString(1, name);
                try (ResultSet r = find.executeQuery()) {
                    if (r.next()) return r.getInt(1);
                }
            } catch (SQLException ignore) {}
        }
        return 0;
    }
}
