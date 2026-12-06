/**
 * Mermaid 围栏支持
 * Hexo 关闭语法高亮后，```mermaid 围栏输出裸 <pre><code>（语言标记丢失），
 * Butterfly 客户端靠 pre > code.mermaid 选择器接管渲染。
 * 本过滤器在渲染后识别 mermaid 语法块，补上 class="mermaid"。
 */
hexo.extend.filter.register('after_post_render', function (data) {
  const MERMAID_RE = /^\s*(graph|flowchart|sequenceDiagram|classDiagram|stateDiagram|erDiagram|journey|gantt|pie|mindmap|timeline|gitGraph|quadrantChart|requirementDiagram|C4Context)\b/

  data.content = data.content.replace(
    /<pre><code class="language-mermaid">([\s\S]*?)<\/code><\/pre>/g,
    (match, code) => '<pre><code class="mermaid">' + code + '</code></pre>'
  )

  // 兜底：无语言标记但内容是 mermaid 语法的裸代码块
  data.content = data.content.replace(
    /<pre><code>([\s\S]*?)<\/code><\/pre>/g,
    (match, code) => {
      const decoded = code
        .replace(/&gt;/g, '>')
        .replace(/&lt;/g, '<')
        .replace(/&amp;/g, '&')
      if (MERMAID_RE.test(decoded)) {
        return '<pre><code class="mermaid">' + code + '</code></pre>'
      }
      return match
    }
  )
  return data
})
