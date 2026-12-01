(() => {
  const root = document.documentElement;
  const reducedMotion = window.matchMedia("(prefers-reduced-motion: reduce)");

  const menu = document.getElementById("site-menu");
  if (menu) {
    const summary = menu.querySelector("summary");
    const photo = menu.querySelector("[data-menu-photo]");
    document.addEventListener("keydown", (event) => {
      if (event.key === "Escape" && menu.open) {
        menu.open = false;
        summary.focus();
      }
    });
    document.addEventListener("pointerdown", (event) => {
      if (menu.open && !menu.contains(event.target)) {
        menu.open = false;
      }
    });
    menu.querySelectorAll("[data-nav-image]").forEach((link) => {
      const preview = () => {
        photo.src = link.dataset.navImage;
      };
      link.addEventListener("pointerenter", preview);
      link.addEventListener("focus", preview);
      link.addEventListener("click", () => {
        menu.open = false;
      });
    });
  }

  const themeToggle = document.querySelector("[data-theme-toggle]");
  if (themeToggle) {
    const labels = { system: "System", light: "Light", dark: "Dark" };
    const nextTheme = { system: "light", light: "dark", dark: "system" };
    const updateLabel = () => {
      themeToggle.textContent = `Theme: ${labels[root.dataset.theme ?? "system"]}`;
    };
    themeToggle.hidden = false;
    updateLabel();
    themeToggle.addEventListener("click", () => {
      const theme = nextTheme[root.dataset.theme ?? "system"];
      if (theme === "system") {
        delete root.dataset.theme;
      } else {
        root.dataset.theme = theme;
      }
      try {
        localStorage.setItem("portfolio-theme", theme);
      } catch {
        // Theme changes still apply to the current page.
      }
      updateLabel();
    });
  }

  if (!reducedMotion.matches && "IntersectionObserver" in window) {
    const revealObserver = new IntersectionObserver((entries) => {
      entries.forEach((entry) => {
        if (entry.isIntersecting) {
          entry.target.classList.add("revealed");
          revealObserver.unobserve(entry.target);
        }
      });
    });
    root.classList.add("has-reveal");
    document.querySelectorAll("[data-reveal]").forEach((element) => revealObserver.observe(element));
  }

  document.querySelectorAll("[data-carousel]").forEach((carousel) => {
    const track = carousel.querySelector("[data-carousel-track]");
    const controls = carousel.querySelector("[data-carousel-controls]");
    const back = carousel.querySelector("[data-carousel-back]");
    const next = carousel.querySelector("[data-carousel-next]");
    if (!track || track.children.length < 2 || !controls || !back || !next) {
      return;
    }
    const step = (direction) => {
      const distance = track.children[1].offsetLeft - track.children[0].offsetLeft;
      track.scrollBy({ left: direction * distance, behavior: reducedMotion.matches ? "auto" : "smooth" });
    };
    const update = () => {
      const maxScroll = track.scrollWidth - track.clientWidth;
      controls.hidden = maxScroll < 2;
      back.disabled = track.scrollLeft < 2;
      next.disabled = track.scrollLeft >= maxScroll - 2;
    };
    back.addEventListener("click", () => step(-1));
    next.addEventListener("click", () => step(1));
    track.addEventListener("scroll", update, { passive: true });
    window.addEventListener("resize", update);
    update();
  });

  const parallax = document.querySelector("[data-parallax]");
  if (parallax && !reducedMotion.matches) {
    let frame = 0;
    const setParallax = () => {
      frame = 0;
      if (reducedMotion.matches) {
        parallax.style.removeProperty("--parallax-offset");
        parallax.style.removeProperty("--parallax-scale");
        return;
      }
      const bounds = parallax.parentElement.getBoundingClientRect();
      if (bounds.bottom <= 0 || bounds.top >= window.innerHeight) {
        return;
      }
      const progress = Math.max(0, Math.min(1, (window.innerHeight - bounds.top) /
        (window.innerHeight + bounds.height)));
      parallax.style.setProperty("--parallax-offset", `${(progress - .5) * 8}%`);
      parallax.style.setProperty("--parallax-scale", (1.08 + progress * .12).toFixed(3));
    };
    const queueParallax = () => {
      if (frame === 0) {
        frame = requestAnimationFrame(setParallax);
      }
    };
    window.addEventListener("scroll", queueParallax, { passive: true });
    window.addEventListener("resize", queueParallax);
    reducedMotion.addEventListener("change", queueParallax);
    queueParallax();
  }

  const trail = document.querySelector("[data-trail]");
  if (trail && !reducedMotion.matches && window.matchMedia("(pointer: fine)").matches) {
    const images = Array.from(trail.querySelectorAll("img"));
    const animations = new WeakMap();
    let lastPoint = null;
    let nextImage = 0;
    trail.parentElement.addEventListener("pointermove", (event) => {
      if (reducedMotion.matches || event.pointerType === "touch") {
        return;
      }
      const bounds = trail.getBoundingClientRect();
      const point = { x: event.clientX - bounds.left, y: event.clientY - bounds.top };
      if (lastPoint && Math.hypot(point.x - lastPoint.x, point.y - lastPoint.y) < 100) {
        return;
      }
      const image = images[nextImage];
      nextImage = (nextImage + 1) % images.length;
      lastPoint = point;
      animations.get(image)?.cancel();
      const translate = `translate(${point.x}px, ${point.y}px) translate(-50%, -50%)`;
      animations.set(image, image.animate([
        { opacity: .78, transform: `${translate} scale(.8)` },
        { opacity: 0, transform: `${translate} scale(1.1)` }
      ], { duration: 850, easing: "ease-out" }));
    });
    trail.parentElement.addEventListener("pointerleave", () => {
      lastPoint = null;
    });
  }
})();
