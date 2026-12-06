package org.group5;

import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import io.javalin.Javalin;
import java.io.File;
import java.util.Scanner;
import java.io.IOException;

public class MainYu {
   public static void main(String[] args)throws IOException {
        Javalin app = Javalin.create(javalinConfig -> {
            javalinConfig.staticFiles.add("/public");
        }).start(8000);
        //ps if you want to load this use http://localhost:8000/indexYu.html

        // api routes be make here u//w//u

        // example API endpoint for refrence
       /* app.get("/api/hello", ctx -> {
            System.out.println("Example api Endpoint");
            ctx.html("hello world uwu");
        });*/

       app.get("/search", ctx -> {
    try (Scanner in = new Scanner(new File("foundlist.txt"))) {
        StringBuilder sb = new StringBuilder();
        while (in.hasNextLine()) {
            sb.append(in.nextLine()+"<br>");
        }
        ctx.result(sb.toString());
         } catch (Exception e) {
        ctx.result("No items have been saved yet.");
    }
});  

        // 2. The Save Lost Route (Top-level, completely independent)
        app.post("/save-lost", ctx -> {
            String userText = ctx.formParam("message");
            if (userText != null) {
                try ( FileOutputStream fost = new FileOutputStream("lostlist.txt",true)) {
                    fost.write((userText + "\n").getBytes(StandardCharsets.UTF_8));
                    ctx.result("Lost item saved successfully!");
                } catch (Exception e) {
                    ctx.status(500).result("Error saving lost item.");
                }
            } else {
                ctx.status(400).result("No text provided.");
            }
        });

        // 3. The Save Found Route (Top-level, completely independent)
        app.post("/save-found", ctx -> {
            String userText = ctx.formParam("message");
            if (userText != null) {
                try (FileOutputStream fos = new FileOutputStream("foundlist.txt",true)) {
                    fos.write((userText + "\n").getBytes(StandardCharsets.UTF_8));
                    ctx.result("Found item saved successfully!");
                } catch (Exception e) {
                    ctx.status(500).result("Error saving found item.");
                }
            } else {
                ctx.status(400).result("No text provided.");
            }
        });
    }
}
