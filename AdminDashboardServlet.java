
package ecommerce;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import jakarta.servlet.*;
import java.io.IOException;
import java.sql.*;

@WebServlet("/admin/dashboard")
public class AdminDashboardServlet extends HttpServlet {

    private boolean ensureAdmin(HttpServletRequest req, HttpServletResponse res) throws IOException {
        Object isAdmin = req.getSession().getAttribute("isAdmin");
        if (!(isAdmin instanceof Boolean) || !((Boolean) isAdmin)) {
            res.sendRedirect(req.getContextPath() + "/login.jsp");
            return false;
        }
        return true;
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse res)
            throws ServletException, IOException {
        if (!ensureAdmin(req, res)) return;

        try (Connection con = DBConnection.getConnection()) {
            req.setAttribute("productsCount", count(con, "SELECT COUNT(*) FROM products"));
            req.setAttribute("usersCount", count(con, "SELECT COUNT(*) FROM users"));
            req.setAttribute("ordersCount", count(con, "SELECT COUNT(*) FROM orders"));
        } catch (Exception e) {
            throw new ServletException(e);
        }

        req.getRequestDispatcher("/admin-dashboard.jsp").forward(req, res);
    }

    private int count(Connection con, String sql) throws Exception {
        try (PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            rs.next();
            return rs.getInt(1);
        }
    }
}
