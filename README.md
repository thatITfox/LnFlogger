# LnFlogger

A small lost and found site. Users report items they lost or found, browse
all reports, and an optional AI analysis points out which lost items might
already have been found.

Built with Java, Javalin 6.7.0 and Maven. No database: everything is stored
in plain text files.

You guys can check out our temporary demo site at: https://lnflogger.maxthecomputerfox.online/

## Pages

| Route      | What it does                                              |
|------------|-----------------------------------------------------------|
| `/`        | Landing page: intro and how to use the site               |
| `/lost`    | Report lost items and browse all lost reports             |
| `/found`   | Report found items and browse all found reports           |
| `/analyze` | AI analysis: which lost items might have been found       |

## API

| Method | Route                    | What it does                                     |
|--------|--------------------------|--------------------------------------------------|
| POST   | `/api/lost-item`         | Report a lost item (form, optional image)        |
| GET    | `/api/lost-item`         | All lost reports as JSON                         |
| POST   | `/api/lost-item/delete`  | Delete a lost report (index + password)          |
| POST   | `/api/found-item`        | Report a found item (form, optional image)       |
| GET    | `/api/found-item`        | All found reports as JSON                        |
| POST   | `/api/found-item/delete` | Delete a found report (index + password)         |
| POST   | `/api/analyze`           | AI analysis of all lost and found reports        |

Uploaded images are served from `/webimages/<image id>`.

## How the data is stored

- `lost.txt` / `found.txt`: one line per report, comma separated (CSV style):
  `name,description,location,contact,imageId,passwordHash`
- The image id is a SHA-256 hash of the file bytes; the image itself is
  stored in `webimages/` (created automatically if missing).
- Reports without an image store `-` in the image column.
- Deletion works image-board style: the reporter picks a password, only its
  SHA-256 hash is stored, and the delete endpoint checks it. Reports without
  a password (or from before this feature) cannot be deleted.

## AI configuration

The analyze feature reads its settings from environment variables or a
`.env` file in the working directory (environment variables example):

```
AI_API_KEY=sk-...
AI_API_URL=https://{host}/v1/chat/completions
AI_MODEL=model-name
PORT=8000
```