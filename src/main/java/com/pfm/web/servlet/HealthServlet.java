package com.pfm.web.servlet;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.io.PrintWriter;

/**
 * Minimal landing and health-check controller for Stage 1 WAR deployment verification.
 */
@WebServlet(name = "HealthServlet", urlPatterns = {"/health", ""})
public class HealthServlet extends HttpServlet {

    private static final String HOME_VIEW = "/WEB-INF/views/home.jsp";

    @Override
    public void init() throws ServletException {
        super.init();
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        String servletPath = req.getServletPath();
        if ("/health".equals(servletPath)) {
            resp.setStatus(HttpServletResponse.SC_OK);
            resp.setContentType("text/plain; charset=UTF-8");
            resp.setCharacterEncoding("UTF-8");
            PrintWriter writer = resp.getWriter();
            writer.write("OK");
            return;
        }
        req.getRequestDispatcher(HOME_VIEW).forward(req, resp);
    }

    @Override
    public void destroy() {
        super.destroy();
    }
}
