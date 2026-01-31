package ecommerce;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.sql.*;

@WebServlet("/orders")
public class UserOrdersServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse res)
            throws ServletException, IOException {

        HttpSession session = req.getSession(false);
        if (session == null || session.getAttribute("userId") == null) {
            res.sendRedirect(req.getContextPath() + "/login.jsp");
            return;
        }

        int userId = (int) session.getAttribute("userId");

        try {
            Connection con = DBConnection.getConnection(); // Keep open for JSP (matches your current pattern)

            // Fetch this user's orders (latest first)
            String sql = "SELECT id, status, total FROM orders WHERE user_id=? ORDER BY id DESC";
            PreparedStatement ps = con.prepareStatement(sql,
                    ResultSet.TYPE_SCROLL_INSENSITIVE,
                    ResultSet.CONCUR_READ_ONLY);
            ps.setInt(1, userId);
            ResultSet rs = ps.executeQuery();

            req.setAttribute("ordersRS", rs);
            req.setAttribute("conn", con);

            // Forward to JSP: /orders.jsp (your current file name)
            req.getRequestDispatcher("/orders.jsp").forward(req, res);

            // NOTE: We don't close rs/con here because JSP iterates it and closes it (as in your page).
        } catch (Exception e) {
            throw new ServletException(e);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse res)
            throws ServletException, IOException {

        String action = req.getParameter("action");
        if (action == null) {
            res.sendRedirect(req.getContextPath() + "/orders");
            return;
        }

        HttpSession session = req.getSession(false);
        if (session == null || session.getAttribute("userId") == null) {
            res.sendRedirect(req.getContextPath() + "/login.jsp");
            return;
        }

        int userId = (int) session.getAttribute("userId");

        switch (action) {
            case "cancel" -> {
                String orderIdStr = req.getParameter("orderId");
                if (orderIdStr == null) {
                    res.sendRedirect(req.getContextPath() + "/orders?error=not_cancellable");
                    return;
                }
                int orderId = Integer.parseInt(orderIdStr);

                try (Connection con = DBConnection.getConnection()) {
                    // Only cancel if this order belongs to the user and is still Processing
                    String sql = "UPDATE orders SET status='Cancelled' " +
                                 "WHERE id=? AND user_id=? AND status='Processing'";
                    try (PreparedStatement ps = con.prepareStatement(sql)) {
                        ps.setInt(1, orderId);
                        ps.setInt(2, userId);
                        int updated = ps.executeUpdate();
                        if (updated == 1) {
                            res.sendRedirect(req.getContextPath() + "/orders?msg=cancelled");
                        } else {
                            res.sendRedirect(req.getContextPath() + "/orders?error=not_cancellable");
                        }
                    }
                } catch (Exception e) {
                    throw new ServletException(e);
                }
            }

            default -> res.sendRedirect(req.getContextPath() + "/orders");
        }
    }
}
