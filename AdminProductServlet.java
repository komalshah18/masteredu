package ecommerce;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import jakarta.servlet.*;
import java.io.IOException;
import java.sql.*;
import java.util.*;

@WebServlet("/admin/products")
public class AdminProductServlet extends HttpServlet {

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
            Statement st = con.createStatement();
            ResultSet rs = st.executeQuery("SELECT * FROM products ORDER BY id DESC");
            req.setAttribute("rs", rs);
            req.getRequestDispatcher("/admin-products.jsp").forward(req, res);
        } catch (Exception e) {
            throw new ServletException(e);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse res)
            throws ServletException, IOException {
        if (!ensureAdmin(req, res)) return;

        String action = req.getParameter("action");
        try (Connection con = DBConnection.getConnection()) {
            if ("add".equals(action)) {
                PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO products(name, description, price) VALUES (?,?,?)");
                ps.setString(1, req.getParameter("name"));
                ps.setString(2, req.getParameter("desc"));
                ps.setDouble(3, Double.parseDouble(req.getParameter("price")));
                ps.executeUpdate();
            } else if ("delete".equals(action)) {
                PreparedStatement ps = con.prepareStatement("DELETE FROM products WHERE id=?");
                ps.setInt(1, Integer.parseInt(req.getParameter("id")));
                ps.executeUpdate();
            }
        } catch (Exception e) {
            throw new ServletException(e);
        }

        res.sendRedirect(req.getContextPath() + "/admin/products");
    }
}
