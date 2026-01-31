package ecommerce;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.util.*;

/**
 * POST /cart   -> add a line to the cart (stored in session)
 * GET  /cart?clear=1 -> clear cart and redirect to cart.jsp
 */
@WebServlet("/cart")
public class CartServlet extends HttpServlet {

    @SuppressWarnings("unchecked")
    private List<Map<String,String>> getOrCreateCart(HttpSession session) {
        Object o = session.getAttribute("cart");
        if (o instanceof List) return (List<Map<String,String>>) o;
        List<Map<String,String>> cart = new ArrayList<>();
        session.setAttribute("cart", cart);
        return cart;
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse res)
            throws ServletException, IOException {
        HttpSession session = req.getSession(true);

        // clear the whole cart
        if ("1".equals(req.getParameter("clear"))) {
            session.setAttribute("cart", new ArrayList<Map<String,String>>());
        }

        res.sendRedirect(req.getContextPath() + "/cart.jsp");
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse res)
            throws ServletException, IOException {
        req.setCharacterEncoding("UTF-8");
        HttpSession session = req.getSession(true);
        List<Map<String,String>> cart = getOrCreateCart(session);

        // Values sent from products.jsp
        String productId = req.getParameter("productId"); // may be null in older flows
        String name      = req.getParameter("product");
        String price     = req.getParameter("price");
        String qty       = req.getParameter("qty");

        if (name == null || price == null) {
            // nothing to add; go back gracefully
            res.sendRedirect(req.getContextPath() + "/products");
            return;
        }

        if (qty == null || qty.isBlank()) qty = "1";
        // store everything as strings (keeps session-cart simple)
        Map<String,String> line = new HashMap<>();
        line.put("productId", productId == null ? "" : productId.trim()); // keep even if empty
        line.put("name", name.trim());
        line.put("price", price.trim());
        line.put("qty", qty.trim());

        cart.add(line);
        res.sendRedirect(req.getContextPath() + "/cart.jsp");
    }
}
