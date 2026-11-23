# Vendored web libraries

What the rich output host page (`web/rich-frame.html`) draws diagrams and math with. Plain
`dist` files, no build step; the plugin serves them to its JCEF frames from the classpath.

| Library | Version | License | Files |
| --- | --- | --- | --- |
| mermaid | 11.17.2 | MIT (`mermaid/LICENSE`) | `mermaid/mermaid.min.js` |
| KaTeX | 0.16.47 | MIT (`katex/LICENSE`) | `katex/katex.min.js`, `katex/katex.min.css`, `katex/fonts/*.woff2` |

Only the woff2 fonts are kept: the stylesheet lists woff2 first and the browser stops at the
first source it supports, so the woff and ttf fallbacks never load in JCEF.

Fetched with:

```sh
npm pack mermaid@11.17.2 katex@0.16.47
tar -xzf mermaid-11.17.2.tgz && tar -xzf katex-0.16.47.tgz
cp package/dist/mermaid.min.js mermaid/  # from the mermaid tarball, plus its LICENSE
cp package/dist/katex.min.js package/dist/katex.min.css katex/  # from the katex tarball
cp package/dist/fonts/*.woff2 katex/fonts/  # plus its LICENSE
```

Upstream draws mermaid with its own `pele` renderer; the plugin uses mermaid.js, see #83.
