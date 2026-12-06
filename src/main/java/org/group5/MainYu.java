package org.group5;

import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import io.javalin.Javalin;
import java.io.File;
import java.util.Scanner;
import java.io.IOException;


 class Item {
    private String itemName;
    private String location;
    private String contactNumber;

    public Item(String itemName, String location, String contactNumber) {
        this.itemName = itemName;
        this.location = location;
        this.contactNumber = contactNumber;
    }

    
    public String toFileString() {
        return "Item: " + itemName + " | Location: " + location + " | Contact: " + contactNumber;
    }
}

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

       app.post("/save-lost", ctx -> {
            String userText = ctx.formParam("message");
            if (userText != null) {
                // 1. Split the user input by commas
                String[] parts = userText.split(",");
                
                // Extract and validate Name
String name = "Unknown Item";
if (parts.length > 0 && !parts[0].trim().isEmpty()) {
    name = parts[0].trim();
}

// Extract and validate Location
String location = "Unknown Location";
if (parts.length > 1 && !parts[1].trim().isEmpty()) {
    location = parts[1].trim();
}

// Extract and validate Contact
String contact = "No Contact";
if (parts.length > 2 && !parts[2].trim().isEmpty()) {
    contact = parts[2].trim();
}
                
                Item lostItem = new Item(name, location, contact);
                
                // 3. Save the formatted string to the file
                try (FileOutputStream fost = new FileOutputStream("lostlist.txt", true)) {
                    fost.write((lostItem.toFileString() + "\n").getBytes(StandardCharsets.UTF_8));
                    ctx.result("Lost item saved successfully!");
                } catch (Exception e) {
                    ctx.status(500).result("Error saving lost item.");
                }
            } else {
                ctx.status(400).result("No text provided.");
            }
        });

        app.post("/save-found", ctx -> {
            String userText = ctx.formParam("message");
            if (userText != null) {
                // 1. Split the user input by commas
                String[] parts = userText.split(",");
                
                // Extract and validate Name
String name = "Unknown Item";
if (parts.length > 0 && !parts[0].trim().isEmpty()) {
    name = parts[0].trim();
}

// Extract and validate Location
String location = "Unknown Location";
if (parts.length > 1 && !parts[1].trim().isEmpty()) {
    location = parts[1].trim();
}

// Extract and validate Contact
String contact = "No Contact";
if (parts.length > 2 && !parts[2].trim().isEmpty()) {
    contact = parts[2].trim();
}
                Item foundItem = new Item(name, location, contact);
                
                // 3. Save the formatted string to the file
                try (FileOutputStream fos = new FileOutputStream("foundlist.txt", true)) {
                    fos.write((foundItem.toFileString() + "\n").getBytes(StandardCharsets.UTF_8));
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
