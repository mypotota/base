/**
 * Mermaid 围栏支持（服务端转换）
 * Butterfly 5.7.3 只渲染 {%- mermaid -%} 标签产出的 .mermaid-wrap 结构
 * （客户端代码里 codeToMermaid 分支被 if (false) 禁用）。
 * 本过滤器把 ```mermaid 围栏在渲染后转成与标签完全等价的 HTML，
 * 之后主题客户端照常：加载 mermaid 库 → 深浅色渲染 → 缩放/新窗口。
 */
hexo.extend.filter.register('after_post_render', function (data) {
  const MERMAID_RE = /^\s*(graph|flowchart|sequenceDiagram|classDiagram|stateDiagram|erDiagram|journey|gantt|pie|mindmap|timeline|gitGraph|quadrantChart|requirementDiagram|C4Context)\b/

  const toWrap = code =>
    '<div class="mermaid-wrap"><pre class="mermaid-src" data-config="{}" hidden>\n' + code + '\n  </pre></div>'

  // 1. 带 language-mermaid 标记的围栏
  data.content = data.content.replace(
    /<pre><code class="language-mermaid">([\s\S]*?)<\/code><\/pre>/g,
    (match, code) => toWrap(code)
  )

  // 2. 兜底：无语言标记但内容是 mermaid 语法的裸代码块
  data.content = data.content.replace(
    /<pre><code>([\s\S]*?)<\/code><\/pre>/g,
    (match, code) => {
      const decoded = code
        .replace(/&gt;/g, '>')
        .replace(/&lt;/g, '<')
        .replace(/&amp;/g, '&')
      return MERMAID_RE.test(decoded) ? toWrap(code) : match
    }
  )
  return data
})
