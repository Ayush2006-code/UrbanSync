package com.urbansync.servlet;

import com.urbansync.exception.ValidationException;
import com.urbansync.model.ScenarioType;
import com.urbansync.dto.PageRequest;
import com.urbansync.util.Input;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.Map;

/**
 * <pre>
 * GET  /api/simulations/definitions       scenarios with parameter specs
 * POST /api/simulations/run               {scenario, parameters: {...}}
 * POST /api/simulations/sweep             {scenario, parameters: {...}}  concurrent, all zones/roads
 * GET  /api/simulations/runs?scenario=&amp;page=&amp;size=
 * GET  /api/simulations/runs/{id}
 * </pre>
 */
@WebServlet(name = "SimulationServlet", urlPatterns = "/api/simulations/*")
public class SimulationServlet extends ApiServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Route r = route(req);
        if (r.is("definitions")) {
            ok(resp, app().simulations().definitions(user(req)));
        } else if (r.is("runs")) {
            Input in = params(req);
            ScenarioType type = in.enumValue("scenario", "Scenario", ScenarioType.class, false);
            PageRequest page = PageRequest.from(in);
            in.validate();
            ok(resp, app().simulations().history(user(req), type, page));
        } else if (r.is("runs", "{id}")) {
            ok(resp, app().simulations().runDetail(user(req), r.id(1)));
        } else {
            super.doGet(req, resp);
        }
    }

    @Override
    @SuppressWarnings("unchecked")
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Route r = route(req);
        if (!r.is("run") && !r.is("sweep")) {
            super.doPost(req, resp);
            return;
        }
        Map<String, Object> body = bodyMap(req);
        Input in = Input.of(body);
        ScenarioType type = in.enumValue("scenario", "Scenario", ScenarioType.class, true);
        in.validate();
        Object parameters = body.get("parameters");
        if (parameters != null && !(parameters instanceof Map)) {
            throw ValidationException.forField("parameters", "Parameters must be an object.");
        }
        Map<String, Object> raw = parameters == null ? Map.of() : (Map<String, Object>) parameters;
        if (r.is("run")) {
            ok(resp, app().simulations().run(user(req), type, raw));
        } else {
            ok(resp, app().simulations().sweep(user(req), type, raw));
        }
    }
}
