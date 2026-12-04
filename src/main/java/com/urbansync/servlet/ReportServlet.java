package com.urbansync.servlet;

import com.urbansync.service.ReportService;
import com.urbansync.service.ReportService.ReportType;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.io.PrintWriter;
import java.util.List;

/**
 * CSV exports: {@code GET /api/reports/{type}.csv?<same filters as the list screen>}
 * where type is incidents, complaints, resources, roads, activity or simulations.
 * Authorization and filter validation happen before any byte is written.
 */
@WebServlet(name = "ReportServlet", urlPatterns = "/api/reports/*")
public class ReportServlet extends ApiServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Route r = route(req);
        if (!r.is("{name}") || !r.segment(0).endsWith(".csv")) {
            super.doGet(req, resp);
            return;
        }
        String name = r.segment(0).substring(0, r.segment(0).length() - 4);
        ReportType type = ReportType.fromPath(name);
        List<List<Object>> rows = app().reports().rows(user(req), type, params(req));

        resp.setStatus(HttpServletResponse.SC_OK);
        resp.setContentType("text/csv;charset=UTF-8");
        resp.setHeader("Content-Disposition", "attachment; filename=\"" + ReportService.fileName(type) + "\"");
        PrintWriter out = resp.getWriter();
        out.write('﻿'); // UTF-8 BOM so Excel detects the encoding
        ReportService.write(rows, out);
        out.flush();
    }
}
