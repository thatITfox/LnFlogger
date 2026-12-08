package org.group5;

import io.javalin.Javalin;

public class Main {
    static void main() {
        Javalin app = Javalin.create(javalinConfig -> {
            javalinConfig.staticFiles.add("/public");
        }).start(8000);

        // route to post found items
        app.post("/api/found-item", ctx -> {
           ctx.result("item reported");
        });

        // route to get a list of found items
        app.get("/api/found-item", ctx -> {
            ctx.result("listing found items");
        });

        // route to post lost items
        app.post("/api/lost-item", ctx -> {
            ctx.result("item reported");
        });

        // route to get a list of lost items
        app.get("/api/lost-item", ctx -> {
            ctx.result("lost items");
        });

    }
}
