import json
import re
import xml.etree.ElementTree as ET
from pathlib import Path


ROOT = Path(__file__).resolve().parents[2]
NS = {"m": "http://maven.apache.org/POM/4.0.0"}


def require(condition: bool, message: str) -> None:
    if not condition:
        raise SystemExit(f"Version check failed: {message}")


pom = ET.parse(ROOT / "pom.xml").getroot()
parent_version = pom.findtext("m:parent/m:version", namespaces=NS)
project_version = pom.findtext("m:version", namespaces=NS)
java_version = pom.findtext("m:properties/m:java.version", namespaces=NS)
frontend = json.loads((ROOT / "frontend/package.json").read_text(encoding="utf-8"))
frontend_version = frontend.get("version", "")
readme = (ROOT / "README.md").read_text(encoding="utf-8")
design = (ROOT / "docs/design.md").read_text(encoding="utf-8")
backend_dockerfile = (ROOT / "Dockerfile").read_text(encoding="utf-8")
frontend_dockerfile = (ROOT / "frontend/Dockerfile").read_text(encoding="utf-8")

require(parent_version == "4.2.1", "Spring Boot parent must remain 4.2.1")
require(java_version == "27", "Maven java.version must remain 27")
require(bool(re.fullmatch(r"\d+\.\d+\.\d+(?:-[A-Za-z0-9.-]+)?", project_version or "")), "Maven project version must be a valid independent Maven release version")
require(bool(re.fullmatch(r"\d+\.\d+\.\d+(?:-[A-Za-z0-9.-]+)?", frontend_version)), "frontend package version must be a valid independent semver-like version")
require(re.search(r"node-version:\s*['\"]?22", (ROOT / ".github/workflows/ci.yml").read_text(encoding="utf-8")) is not None, "CI must use Node.js 22")
require("eclipse-temurin:27-jdk" in backend_dockerfile, "backend Dockerfile must build and run on Java 27")
require("node:22" in frontend_dockerfile, "frontend Dockerfile must build on Node.js 22")
for document_name, content in (("README.md", readme), ("docs/design.md", design)):
    require("Java 27" in content and "Spring Boot 4.2.1" in content, f"{document_name} must document Java 27 and Spring Boot 4.2.1")
    require("Node.js 22" in content, f"{document_name} must document Node.js 22")

print(f"Project versions are consistent: Spring Boot {parent_version}, Java {java_version}, Maven {project_version}, frontend package {frontend_version}, Node.js 22.")
print("Maven and frontend package versions are validated independently; equality is intentionally not required.")
