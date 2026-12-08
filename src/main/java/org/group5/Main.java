package org.group5;

import io.javalin.Javalin;
import io.javalin.http.Context;
import io.javalin.http.UploadedFile;
import io.javalin.http.staticfiles.Location;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;

public class Main {

    // where the reports and images are stored (relative to the working directory)
    private static final Path LOST_FILE = Paths.get("lost.txt");
    private static final Path FOUND_FILE = Paths.get("found.txt");
    private static final Path IMAGE_DIR = Paths.get("webimages");

    // one report: name, description, location, contact details, image id,
    // and the hash of the password that allows deleting the report.
    // stored as a comma separated line (like a csv file) in lost.txt / found.txt
    public record Item(String name, String description, String location, String contact, String imageId, String passwordHash) {}

    // what the api gives back for one report (the password hash is not exposed)
    public record PublicItem(String name, String description, String location, String contact, String imageId) {}

    // answer of a report submission or deletion
    public record ReportResult(String status, String imageId, String message) {}

    public static void main(String[] args) throws IOException {
        // make sure the image folder and the data files exist
        Files.createDirectories(IMAGE_DIR);
        if (Files.notExists(LOST_FILE)) Files.createFile(LOST_FILE);
        if (Files.notExists(FOUND_FILE)) Files.createFile(FOUND_FILE);

        Javalin app = Javalin.create(javalinConfig -> {
            javalinConfig.staticFiles.add("/public", Location.CLASSPATH);
            // serve uploaded images from webimages/ at /webimages/<image id>
            javalinConfig.staticFiles.add(staticFileConfig -> {
                staticFileConfig.directory = IMAGE_DIR.toString();
                staticFileConfig.location = Location.EXTERNAL;
                staticFileConfig.hostedPath = "/webimages";
            });
        }).start(8000);

        // route to post found items
        app.post("/api/found-item", ctx -> ctx.json(saveReport(ctx, FOUND_FILE)));

        // route to get a list of found items
        app.get("/api/found-item", ctx -> ctx.json(toPublicItems(readItems(FOUND_FILE))));

        // route to delete a found report (index + password)
        app.post("/api/found-item/delete", ctx -> ctx.json(deleteReport(ctx, FOUND_FILE)));

        // route to post lost items
        app.post("/api/lost-item", ctx -> ctx.json(saveReport(ctx, LOST_FILE)));

        // route to get a list of lost items
        app.get("/api/lost-item", ctx -> ctx.json(toPublicItems(readItems(LOST_FILE))));

        // route to delete a lost report (index + password)
        app.post("/api/lost-item/delete", ctx -> ctx.json(deleteReport(ctx, LOST_FILE)));
    }

    /**
     * Reads the report fields from the form, saves the optional image into
     * webimages/ under a hash generated id, and appends the record to the file.
     */
    private static ReportResult saveReport(Context ctx, Path file) throws Exception {
        String name = orEmpty(ctx.formParam("name"));
        String description = orEmpty(ctx.formParam("description"));
        String location = orEmpty(ctx.formParam("location"));
        String contact = orEmpty(ctx.formParam("contact"));
        String password = orEmpty(ctx.formParam("password"));

        if (name.isBlank() || description.isBlank()) {
            ctx.status(400);
            return new ReportResult("error", null, "name and description are required");
        }

        // optional image: stored in webimages/ under a SHA-256 hash id
        String imageId = "-"; // "-" means the report has no image
        UploadedFile upload = ctx.uploadedFile("image");
        if (upload != null && upload.size() > 0 && upload.contentType() != null && upload.contentType().startsWith("image/")) {
            byte[] bytes;
            try (InputStream in = upload.content()) {
                bytes = in.readAllBytes();
            }
            imageId = sha256Hex(bytes) + imageExtension(upload);
            Files.write(IMAGE_DIR.resolve(imageId), bytes);
        }

        // the password is only stored as its hash; "-" means no password was given
        String passwordHash = password.isBlank() ? "-" : sha256Hex(password.getBytes(StandardCharsets.UTF_8));

        String line = toCsvLine(name, description, location, contact, imageId, passwordHash);
        synchronized (Main.class) {
            Files.write(file, (line + System.lineSeparator()).getBytes(StandardCharsets.UTF_8),
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        }
        return new ReportResult("ok", imageId, null);
    }

    /**
     * Deletes the report at the given line index when the password matches
     * the stored hash. Also removes the image of the deleted report.
     */
    private static ReportResult deleteReport(Context ctx, Path file) throws Exception {
        int index;
        try {
            index = Integer.parseInt(orEmpty(ctx.formParam("index")));
        } catch (NumberFormatException e) {
            ctx.status(400);
            return new ReportResult("error", null, "invalid index");
        }
        String password = orEmpty(ctx.formParam("password"));

        // read all lines into a plain array with a counter
        String[] lines = new String[16];
        int count = 0;
        try (BufferedReader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (count == lines.length) lines = grow(lines);
                lines[count++] = line;
            }
        }
        if (index < 0 || index >= count) {
            ctx.status(404);
            return new ReportResult("error", null, "no report with that index");
        }

        // check the password against the stored hash
        String[] f = parseCsvLine(lines[index]);
        String passwordHash = f.length > 5 ? f[5] : "";
        String imageId = f.length > 4 ? f[4] : "-";
        if (passwordHash.isBlank() || passwordHash.equals("-")) {
            ctx.status(403);
            return new ReportResult("error", null, "this report has no password and cannot be deleted");
        }
        if (password.isBlank() || !sha256Hex(password.getBytes(StandardCharsets.UTF_8)).equals(passwordHash)) {
            ctx.status(403);
            return new ReportResult("error", null, "wrong password");
        }

        // rewrite the file without the deleted line
        synchronized (Main.class) {
            try (var writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING)) {
                for (int i = 0; i < count; i++) {
                    if (i == index) continue;
                    writer.write(lines[i]);
                    writer.write(System.lineSeparator());
                }
            }
            if (!imageId.equals("-")) {
                Files.deleteIfExists(IMAGE_DIR.resolve(imageId));
            }
        }
        return new ReportResult("ok", null, null);
    }

    /**
     * Reads every record of the file into a plain Item[] array.
     * The array grows while reading; it is returned with its exact size.
     */
    private static Item[] readItems(Path file) throws IOException {
        Item[] items = new Item[16];
        int count = 0;
        try (BufferedReader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isBlank()) continue;
                String[] f = parseCsvLine(line);
                if (count == items.length) items = grow(items);
                items[count++] = new Item(
                        f.length > 0 ? f[0] : "",
                        f.length > 1 ? f[1] : "",
                        f.length > 2 ? f[2] : "",
                        f.length > 3 ? f[3] : "",
                        f.length > 4 ? f[4] : "-",
                        f.length > 5 ? f[5] : "");
            }
        }
        // copy to an array of the exact size
        Item[] result = new Item[count];
        for (int i = 0; i < count; i++) {
            result[i] = items[i];
        }
        return result;
    }

    /** copies the items without the password hash, for the api answers */
    private static PublicItem[] toPublicItems(Item[] items) {
        PublicItem[] result = new PublicItem[items.length];
        for (int i = 0; i < items.length; i++) {
            Item item = items[i];
            result[i] = new PublicItem(item.name(), item.description(), item.location(), item.contact(), item.imageId());
        }
        return result;
    }

    private static String sha256Hex(byte[] bytes) throws Exception {
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(bytes);
        StringBuilder hex = new StringBuilder(digest.length * 2);
        for (byte b : digest) hex.append(String.format("%02x", b));
        return hex.toString();
    }

    /** file extension for the stored image, taken from the upload type or file name */
    private static String imageExtension(UploadedFile upload) {
        if (upload.contentType() != null) {
            String sub = upload.contentType().substring(upload.contentType().indexOf('/') + 1);
            if (sub.matches("[a-zA-Z0-9]{1,8}")) return "." + sub.toLowerCase();
        }
        String name = upload.filename();
        int dot = name == null ? -1 : name.lastIndexOf('.');
        if (dot >= 0) {
            String candidate = name.substring(dot + 1);
            if (candidate.matches("[a-zA-Z0-9]{1,8}")) return "." + candidate.toLowerCase();
        }
        return ".jpg";
    }

    // ---- csv style helpers (fields with , " or newlines get quoted) ----

    private static String toCsvLine(String... fields) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < fields.length; i++) {
            if (i > 0) sb.append(',');
            String f = fields[i] == null ? "" : fields[i];
            if (f.contains(",") || f.contains("\"") || f.contains("\n") || f.contains("\r")) {
                sb.append('"').append(f.replace("\"", "\"\"")).append('"');
            } else {
                sb.append(f);
            }
        }
        return sb.toString();
    }

    /** splits one csv line into its fields, using a plain array with a counter */
    private static String[] parseCsvLine(String line) {
        String[] fields = new String[8];
        int count = 0;
        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < line.length() && line.charAt(i + 1) == '"') { current.append('"'); i++; }
                    else inQuotes = false;
                } else {
                    current.append(c);
                }
            } else if (c == '"') {
                inQuotes = true;
            } else if (c == ',') {
                if (count == fields.length) fields = grow(fields);
                fields[count++] = current.toString();
                current.setLength(0);
            } else {
                current.append(c);
            }
        }
        if (count == fields.length) fields = grow(fields);
        fields[count++] = current.toString();
        // copy to an array of the exact size
        String[] result = new String[count];
        for (int i = 0; i < count; i++) {
            result[i] = fields[i];
        }
        return result;
    }

    /** doubles the size of a full Item[] array, copying with a loop */
    private static Item[] grow(Item[] array) {
        Item[] bigger = new Item[array.length * 2];
        for (int i = 0; i < array.length; i++) {
            bigger[i] = array[i];
        }
        return bigger;
    }

    /** doubles the size of a full String[] array, copying with a loop */
    private static String[] grow(String[] array) {
        String[] bigger = new String[array.length * 2];
        for (int i = 0; i < array.length; i++) {
            bigger[i] = array[i];
        }
        return bigger;
    }

    private static String orEmpty(String s) {
        return s == null ? "" : s.trim();
    }
}
