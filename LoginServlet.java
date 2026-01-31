package ecommerce;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import jakarta.servlet.*;
import java.io.IOException;
import java.sql.*;

@WebServlet("/login")
public class LoginServlet extends HttpServlet {

   
    private static final String ADMIN_EMAIL = "admin@shop.test";
    private static final String ADMIN_USER  = "admin1";
    private static final String ADMIN_PASS  = "admin123";

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse res)
            throws ServletException, IOException {

        // Trim/normalize inputs
        String rawUser = req.getParameter("email");
        String rawPass = req.getParameter("password");
        String user = rawUser == null ? "" : rawUser.trim();
        String pass = rawPass == null ? "" : rawPass.trim();

        // --- Admin path: allow email OR username for admin ---
        boolean isAdminLogin =
            (user.equalsIgnoreCase(ADMIN_EMAIL) || user.equalsIgnoreCase(ADMIN_USER))
            && ADMIN_PASS.equals(pass);

        if (isAdminLogin) {
            HttpSession s = req.getSession();
            s.setAttribute("userId", -1);
            s.setAttribute("userName", "Admin");
            s.setAttribute("isAdmin", true);
            res.sendRedirect(req.getContextPath() + "/admin/dashboard");
            return;
        }

        // --- User path: email (case-insensitive) OR username (name column) ---
        try (Connection con = DBConnection.getConnection()) {
            PreparedStatement ps;
            if (user.contains("@")) {
                ps = con.prepareStatement(
                    "SELECT id,name FROM users WHERE LOWER(email)=LOWER(?) AND password=?");
                ps.setString(1, user.toLowerCase());
                ps.setString(2, pass);
            } else {
                ps = con.prepareStatement(
                    "SELECT id,name FROM users WHERE name=? AND password=?");
                ps.setString(1, user);
                ps.setString(2, pass);
            }

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    HttpSession s = req.getSession();
                    s.setAttribute("userId", rs.getInt("id"));
                    s.setAttribute("userName", rs.getString("name"));
                    s.setAttribute("isAdmin", false);
                    res.sendRedirect(req.getContextPath() + "/products");
                } else {
                    res.sendRedirect("login.jsp?error=1");
                }
            }
        } catch (SQLException e) {
            throw new ServletException(e);
        }
    }
}
