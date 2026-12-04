package org.group5;

import io.javalin.Javalin;

public class Main {
    static void main() {
        Javalin app = Javalin.create(javalinConfig -> {
            javalinConfig.staticFiles.add("/public");
        }).start(8000);

        // api routes be make here u//w//u

        // example API endpoint for refrence
        app.get("/api/hello", ctx -> {
            System.out.println("Example api Endpoint");
            ctx.html("hello world uwu");
        });
    }
}
