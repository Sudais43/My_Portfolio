"""Render the public Spring Boot pages from a packaged JAR for static hosting."""

import os
import re
import shutil
import subprocess
import sys
import time
import urllib.error
import urllib.request
import xml.etree.ElementTree as ET
from pathlib import Path
from tempfile import TemporaryDirectory


ROOT = Path(__file__).resolve().parents[1]
EXPORT_ORIGIN = "https://portfolio.example.invalid"


def export_pages(jar, staging):
    env = {key: os.environ[key] for key in ("PATH", "JAVA_HOME", "HOME") if key in os.environ}
    env.update(SPRING_PROFILES_ACTIVE="prod", PORTFOLIO_BASE_URL=EXPORT_ORIGIN)
    log = staging / "server.log"
    with log.open("wb") as output:
        server = subprocess.Popen(
            ["java", "-Djava.awt.headless=true", "-jar", str(jar), "--server.address=127.0.0.1",
             "--server.port=0", "--portfolio.showcase=true"],
            env=env, stdout=output, stderr=subprocess.STDOUT,
        )
        try:
            until = time.monotonic() + 30
            while server.poll() is None and time.monotonic() < until:
                port = re.search(r"Tomcat started on port (\d+)", log.read_text())
                if port:
                    break
                time.sleep(0.2)
            else:
                raise RuntimeError(f"Spring Boot did not start:\n{log.read_text()}")

            local = f"http://127.0.0.1:{port[1]}"
            pages = staging / "pages"
            pages.mkdir()

            def fetch(path, accept="*/*"):
                request = urllib.request.Request(local + path, headers={"Accept": accept})
                with urllib.request.urlopen(request, timeout=10) as response:
                    return response.read()

            sitemap = fetch("/sitemap.xml")
            (pages / "sitemap.xml").write_bytes(sitemap)
            (pages / "robots.txt").write_bytes(fetch("/robots.txt").replace(b"Disallow: /login\n", b""))
            (pages / "og.png").write_bytes(fetch("/og"))
            for loc in ET.fromstring(sitemap).findall(".//{*}loc"):
                path = loc.text.removeprefix(EXPORT_ORIGIN)
                if not re.fullmatch(r"/(?:[a-z0-9_-]+(?:/[a-z0-9_-]+)*)?", path):
                    raise ValueError(f"Unexpected path in sitemap: {loc.text}")
                file = pages / ("index.html" if path == "/" else f"{path[1:]}.html")
                file.parent.mkdir(parents=True, exist_ok=True)
                file.write_bytes(replace_image_url(fetch(path)))

            try:
                fetch("/404", "text/html")
            except urllib.error.HTTPError as error:
                if error.code != 404:
                    raise
                with error:
                    (pages / "404.html").write_bytes(replace_image_url(error.read()))
            else:
                raise RuntimeError("Expected /404 to return the site's 404 page")

            destination = ROOT / "static-pages"
            if destination.exists():
                shutil.rmtree(destination)
            shutil.copytree(pages, destination)
        finally:
            if server.poll() is None:
                server.terminate()
                server.wait(timeout=10)


def replace_image_url(html):
    return html.replace(f'{EXPORT_ORIGIN}/og"'.encode(), f'{EXPORT_ORIGIN}/og.png"'.encode())


if __name__ == "__main__":
    jar = Path(sys.argv[1]).resolve() if len(sys.argv) > 1 else ROOT / "target/portfolio-1.0.0.jar"
    with TemporaryDirectory(prefix="portfolio-export-") as temp:
        export_pages(jar, Path(temp))
