package ecommerce;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import jakarta.servlet.*;
import java.io.IOException;
import java.sql.*;

@WebServlet("/admin/orders")
public class AdminOrdersServlet extends HttpServlet {

    private boolean ensureAdmin(HttpServletRequest req, HttpServletResponse res) throws IOException {
        Object isAdmin = req.getSession().getAttribute("isAdmin");
        if (!(isAdmin instanceof Boolean) || !((Boolean) isAdmin)) {
            res.sendRedirect(req.getContextPath() + "/admin-login.jsp");
            return false;
        }
        return true;
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse res)
            throws ServletException, IOException {
        if (!ensureAdmin(req, res)) return;

        try {
            Connection con = DBConnection.getConnection();
            Statement st = con.createStatement(ResultSet.TYPE_SCROLL_INSENSITIVE, ResultSet.CONCUR_READ_ONLY);
            ResultSet rs = st.executeQuery(
               "SELECT o.id, u.name AS customer, o.total, o.status, o.order_date " +
               "FROM orders o JOIN users u ON u.id=o.user_id ORDER BY o.id DESC");
            req.setAttribute("ordersRS", rs);
            req.setAttribute("conn", con);
            req.getRequestDispatcher("/admin-orders.jsp").forward(req, res);
        } catch (Exception e) { throw new ServletException(e); }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse res)
            throws ServletException, IOException {
        if (!ensureAdmin(req, res)) return;

        int orderId = Integer.parseInt(req.getParameter("orderId"));
        String status = req.getParameter("status"); // Processing / Shipped / Delivered / Cancelled

        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement("UPDATE orders SET status=? WHERE id=?")) {
            ps.setString(1, status);
            ps.setInt(2, orderId);
            ps.executeUpdate();
        } catch (Exception e) { throw new ServletException(e); }

        res.sendRedirect(req.getContextPath() + "/admin/orders");
    }
}
