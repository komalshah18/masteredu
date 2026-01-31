package ecommerce;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import jakarta.servlet.*;
import java.io.IOException;
import java.sql.*;
import java.util.*;

@WebServlet("/products")
public class ProductServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse res)
            throws ServletException, IOException {

        String category = trim(req.getParameter("category"));          // e.g., Smartphones
        String[] brands = req.getParameterValues("brand");             // e.g., Samsung,Apple
        String minStr   = trim(req.getParameter("min"));               // min price
        String maxStr   = trim(req.getParameter("max"));               // max price
        String q        = trim(req.getParameter("q"));                 // search term

        StringBuilder sql = new StringBuilder(
            "SELECT id,name,description,price,image,category,brand " +
            "FROM products WHERE 1=1 "
        );

        List<Object> params = new ArrayList<>();

        // If you use soft-delete, uncomment:
        // sql.append(" AND is_active=1 ");

        if (category != null && !category.isEmpty()) {
            sql.append(" AND category = ? ");
            params.add(category);
        }

        if (brands != null && brands.length > 0) {
            sql.append(" AND brand IN (");
            for (int i = 0; i < brands.length; i++) {
                sql.append(i == 0 ? "?" : ",?");
                params.add(brands[i]);
            }
            sql.append(") ");
        }

        if (minStr != null && !minStr.isEmpty()) {
            sql.append(" AND price >= ? ");
            params.add(Double.parseDouble(minStr));
        }
        if (maxStr != null && !maxStr.isEmpty()) {
            sql.append(" AND price <= ? ");
            params.add(Double.parseDouble(maxStr));
        }

        if (q != null && !q.isEmpty()) {
            sql.append(" AND (LOWER(name) LIKE ? OR LOWER(description) LIKE ?) ");
            String pat = "%" + q.toLowerCase() + "%";
            params.add(pat); params.add(pat);
        }

        sql.append(" ORDER BY category ASC, brand ASC, name ASC");

        try {
            Connection con = DBConnection.getConnection();

            PreparedStatement ps = con.prepareStatement(
                sql.toString(),
                ResultSet.TYPE_SCROLL_INSENSITIVE,
                ResultSet.CONCUR_READ_ONLY
            );

            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }

            ResultSet rs = ps.executeQuery();

            // Also fetch distinct categories and brands for the filter UI
            Statement s2 = con.createStatement();
            ResultSet rsCats   = s2.executeQuery("SELECT DISTINCT category FROM products ORDER BY category");
            // Need separate statement for brands
            Statement s3 = con.createStatement();
            ResultSet rsBrands = s3.executeQuery("SELECT DISTINCT brand FROM products ORDER BY brand");

            req.setAttribute("productsRS", rs);
            req.setAttribute("conn", con);        // we’ll close in JSP after iterating
            req.setAttribute("catsRS", rsCats);
            req.setAttribute("brandsRS", rsBrands);

            req.getRequestDispatcher("products.jsp").forward(req, res);
        } catch (Exception e) {
            throw new ServletException(e);
        }
    }

    private String trim(String s) { return s == null ? null : s.trim(); }
}
