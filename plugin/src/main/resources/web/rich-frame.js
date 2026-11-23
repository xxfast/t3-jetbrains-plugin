// The host page of the plugin's rich output frames: one JCEF browser shows one of an HTML
// artifact, an MCP app, a mermaid diagram or a math block. Kotlin drives it through
// `window.__t3host.receive(message)` and hears back through `window.__t3Send(json)`, which
// the plugin injects once the page has loaded (RichFrameBrowser.kt).
//
// Isolation: an artifact or app goes in an <iframe sandbox="allow-scripts allow-forms">, with
// the server's `Content-Security-Policy: sandbox` header on the document it loads. The page
// never grants `allow-same-origin`, so the framed document has an opaque origin: it can't read
// this page, the plugin's resources, or the server's API with the session's credentials. The
// only way across is postMessage, relayed here only for messages whose source is the frame's
// own window, as upstream's HtmlRenderFrame.tsx and McpAppFrame.tsx do. Mermaid and KaTeX run
// in this page itself: mermaid at securityLevel "strict", KaTeX with trust off.
(function () {
  "use strict";

  var MESSAGE_TYPE_READY = "ready";
  var HOST_CONTEXT_CHANGED = "ui/notifications/host-context-changed";
  var SIZE_CHANGED = "ui/notifications/size-changed";
  var OPEN_LINK = "ui/open-link";
  // The MCP apps SDK sends its requests here; the plugin's McpAppHost answers them.

  var queue = [];
  var attached = false;
  var state = { mode: null, theme: "dark", source: "", sources: [], display: true, frame: null };
  var lastHeight = -1;
  var content = document.getElementById("content");

  function send(message) {
    if (!attached || typeof window.__t3Send !== "function") {
      queue.push(message);
      return;
    }
    window.__t3Send(JSON.stringify(message));
  }

  function reportHeight() {
    var height = Math.ceil(content.getBoundingClientRect().height);
    if (height === lastHeight) return;
    lastHeight = height;
    send({ type: "height", height: height });
  }

  if (window.ResizeObserver) {
    new ResizeObserver(function () {
      if (state.mode === "mermaid" || state.mode === "math") reportHeight();
    }).observe(content);
  }

  function hostContextMessage() {
    return {
      jsonrpc: "2.0",
      method: HOST_CONTEXT_CHANGED,
      params: { theme: state.theme, styles: { variables: state.variables || {} } },
    };
  }

  function postToFrame(message) {
    var frame = state.frame;
    if (!frame || !frame.contentWindow) return;
    // "*": the framed document has an opaque origin, so there's no origin to name. The window
    // reference scopes delivery to this frame, as upstream notes.
    frame.contentWindow.postMessage(message, "*");
  }

  function applyPageColors() {
    document.documentElement.style.colorScheme = state.theme;
    document.body.style.background = state.background || "transparent";
    document.body.style.color = state.foreground || (state.theme === "dark" ? "#dfe1e5" : "#1f2328");
  }

  function mountFrame(init, allow) {
    document.documentElement.classList.add("frame");
    content.className = "";
    content.innerHTML = "";
    var frame = document.createElement("iframe");
    frame.className = "artifact";
    frame.setAttribute("title", init.title || "");
    // Never `allow-same-origin`, see the note at the top.
    frame.setAttribute("sandbox", "allow-scripts allow-forms");
    if (allow) frame.setAttribute("allow", allow);
    frame.addEventListener("load", function () {
      send({ type: "loaded" });
      if (state.mode === "html") postToFrame(hostContextMessage());
    });
    frame.src = init.src;
    state.frame = frame;
    content.appendChild(frame);
  }

  window.addEventListener("message", function (event) {
    var frame = state.frame;
    if (!frame || event.source !== frame.contentWindow) return;
    var data = event.data;
    if (!data || data.jsonrpc !== "2.0") return;
    if (state.mode === "mcp-app") {
      send({ type: "message", message: data });
      return;
    }
    if (state.mode !== "html") return;
    // The artifact's bootstrap (packages/shared/src/htmlRender.ts): its height, its links. The
    // image, keydown and shortcut notifications are for the web app's own overlays.
    if (data.method === SIZE_CHANGED) {
      var height = data.params && data.params.height;
      if (typeof height === "number" && isFinite(height) && height > 0) {
        send({ type: "height", height: height });
      }
    } else if (data.method === OPEN_LINK && data.params && typeof data.params.url === "string") {
      if (/^https?:\/\//i.test(data.params.url)) send({ type: "open-link", url: data.params.url });
      if (data.id !== undefined) postToFrame({ jsonrpc: "2.0", id: data.id, result: {} });
    }
  });

  var loading = {};
  function loadScript(src, done) {
    if (loading[src] === true) return done();
    if (Array.isArray(loading[src])) return loading[src].push(done);
    loading[src] = [done];
    var script = document.createElement("script");
    script.src = src;
    script.onload = function () {
      var waiting = loading[src];
      loading[src] = true;
      waiting.forEach(function (callback) { callback(); });
    };
    script.onerror = function () {
      loading[src] = undefined;
      send({ type: "error", message: "The renderer failed to load.", load: true });
    };
    document.head.appendChild(script);
  }

  function loadStyle(href) {
    if (document.querySelector('link[href="' + href + '"]')) return;
    var link = document.createElement("link");
    link.rel = "stylesheet";
    link.href = href;
    document.head.appendChild(link);
  }

  var renderSerial = 0;

  function renderMermaid() {
    var serial = ++renderSerial;
    content.className = "measured diagram";
    loadScript("vendor/mermaid/mermaid.min.js", function () {
      if (serial !== renderSerial) return;
      try {
        window.mermaid.initialize({
          startOnLoad: false,
          securityLevel: "strict",
          suppressErrorRendering: true,
          theme: state.theme === "dark" ? "dark" : "default",
        });
      } catch (error) {
        send({ type: "error", message: String(error && error.message || error) });
        return;
      }
      window.mermaid.render("t3-mermaid-" + serial, state.source).then(function (result) {
        if (serial !== renderSerial) return;
        content.innerHTML = result.svg;
        var svg = content.querySelector("svg");
        if (svg) {
          svg.removeAttribute("height");
          svg.style.maxWidth = "100%";
          svg.addEventListener("click", function () {
            var markup = new XMLSerializer().serializeToString(svg);
            send({ type: "expand", url: "data:image/svg+xml;charset=utf-8," + encodeURIComponent(markup) });
          });
        }
        send({ type: "rendered" });
        reportHeight();
      }).catch(function (error) {
        if (serial !== renderSerial) return;
        content.innerHTML = "";
        send({ type: "error", message: String(error && error.message || error) });
      });
    });
  }

  function renderMath() {
    var serial = ++renderSerial;
    content.className = "measured math";
    loadStyle("vendor/katex/katex.min.css");
    loadScript("vendor/katex/katex.min.js", function () {
      if (serial !== renderSerial) return;
      // Upstream's options (apps/web/src/components/chat/MathTypeset.tsx): no \href or other
      // active HTML with trust off, and a retry with literal percents escaped, which Kotlin
      // passes as the second source (escapeLiteralPercents).
      var options = {
        displayMode: state.display,
        output: "htmlAndMathml",
        throwOnError: true,
        trust: false,
        strict: "ignore",
        maxSize: 20,
        maxExpand: 1000,
      };
      var failure = null;
      for (var index = 0; index < state.sources.length; index += 1) {
        try {
          window.katex.render(state.sources[index], content, options);
          send({ type: "rendered" });
          reportHeight();
          return;
        } catch (error) {
          failure = error;
        }
      }
      content.innerHTML = "";
      send({ type: "error", message: String(failure && failure.message || failure) });
    });
  }

  window.__t3host = {
    attached: function () {
      attached = true;
      var pending = queue;
      queue = [];
      pending.forEach(send);
      send({ type: MESSAGE_TYPE_READY });
    },
    receive: function (message) {
      if (!message || typeof message.type !== "string") return;
      switch (message.type) {
        case "init":
          state.mode = message.mode;
          state.theme = message.theme === "light" ? "light" : "dark";
          state.background = message.background;
          state.foreground = message.foreground;
          state.variables = message.variables;
          applyPageColors();
          if (message.mode === "html") {
            mountFrame(message, null);
          } else if (message.mode === "mcp-app") {
            mountFrame(message, message.allow || null);
          } else if (message.mode === "mermaid") {
            state.source = String(message.source || "");
            renderMermaid();
          } else if (message.mode === "math") {
            state.sources = Array.isArray(message.sources) ? message.sources : [String(message.source || "")];
            state.display = message.display !== false;
            renderMath();
          }
          return;
        case "theme":
          state.theme = message.theme === "light" ? "light" : "dark";
          state.background = message.background;
          state.foreground = message.foreground;
          state.variables = message.variables;
          applyPageColors();
          if (state.mode === "html") postToFrame(hostContextMessage());
          if (state.mode === "mermaid") renderMermaid();
          return;
        case "post":
          // Kotlin's answer or notification for the app, relayed as is
          postToFrame(message.message);
          return;
        default:
      }
    },
  };
})();
