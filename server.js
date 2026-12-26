import express from "express";
import path from "node:path";
import { fileURLToPath } from "node:url";

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);

const app = express();
const PORT = Number.parseInt(process.env.PORT || "3000", 10);
const HOST = "0.0.0.0";

const adminWebDir = path.join(__dirname, "admin-web");
const docsDir = path.join(__dirname, "docs");
const publicDir = path.join(__dirname, "public");

const ignoredAdminFiles = new Set(["/firebase.hosting.json", "/README.md"]);

app.disable("x-powered-by");

app.get("/api/health", (_req, res) => {
  res.json({ status: "ok" });
});

app.use("/docs", express.static(docsDir, { extensions: ["html"] }));
app.use("/public", express.static(publicDir));

// Mirror ignore rules from admin-web/firebase.hosting.json
app.use((req, res, next) => {
  if (ignoredAdminFiles.has(req.path) || req.path.split("/").some((part) => part.startsWith("."))) {
    return res.status(404).end();
  }
  return next();
});

app.use(express.static(adminWebDir));

// Mirror rewrite rule from admin-web/firebase.hosting.json
app.use((req, res) => {
  if (req.method !== "GET" && req.method !== "HEAD") {
    return res.status(404).json({ error: "Not found" });
  }
  return res.sendFile(path.join(adminWebDir, "index.html"));
});

app.listen(PORT, HOST, () => {
  console.log(`Fen Shop Admin Web running at http://${HOST}:${PORT}`);
});
