package com.urbansync.servlet;

import com.urbansync.dto.Filters.RoadFilter;
import com.urbansync.model.Road;
import com.urbansync.util.Input;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.List;

/**
 * <pre>
 * GET  /api/traffic/roads?q=&amp;zoneId=&amp;status=&amp;level=   roads + level summary
 * POST /api/traffic/roads                         create road (ADMIN)
 * GET  /api/traffic/roads/{id}                    road, recent readings, 14-day trend
 * PUT  /api/traffic/roads/{id}                    edit road details (ADMIN)
 * POST /api/traffic/roads/{id}/update             traffic update {volumeVph, avgSpeedKmph, status, statusReason, note}
 * GET  /api/traffic/trend?days=                   city-wide daily average congestion
 * </pre>
 */
@WebServlet(name = "TrafficServlet", urlPatterns = "/api/traffic/*")
public class TrafficServlet extends ApiServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Route r = route(req);
        if (r.is("roads")) {
            Input in = params(req);
            RoadFilter filter = RoadFilter.from(in);
            in.validate();
            List<Road> roads = app().traffic().list(user(req), filter);
            ok(resp, map("items", roads, "summary", app().traffic().summary(roads)));
        } else if (r.is("roads", "{id}")) {
            ok(resp, app().traffic().detail(user(req), r.id(1)));
        } else if (r.is("trend")) {
            Input in = params(req);
            Integer days = in.integer("days", "Days", false, 3, 60);
            in.validate();
            ok(resp, app().traffic().cityTrend(user(req), days == null ? 14 : days));
        } else {
            super.doGet(req, resp);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Route r = route(req);
        if (r.is("roads")) {
            created(resp, app().traffic().createRoad(user(req), body(req)));
        } else if (r.is("roads", "{id}", "update")) {
            ok(resp, app().traffic().updateTraffic(user(req), r.id(1), body(req)));
        } else {
            super.doPost(req, resp);
        }
    }

    @Override
    protected void doPut(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Route r = route(req);
        if (r.is("roads", "{id}")) {
            ok(resp, app().traffic().updateRoad(user(req), r.id(1), body(req)));
        } else {
            super.doPut(req, resp);
        }
    }
}
