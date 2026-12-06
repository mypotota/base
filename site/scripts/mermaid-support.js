/**
 * Mermaid 围栏支持（服务端转换，兼容 hljs 高亮输出）
 * Butterfly 5.7.3 只渲染 {%- mermaid -%} 标签产出的 .mermaid-wrap 结构
 * （客户端 codeToMermaid 分支被 if(false) 禁用）。
 *
 * Hexo 高亮输出类名为 `hljs mermaid`（无 language- 前缀），
 * 本过滤器统一识别含 mermaid 词元的代码块，剥掉着色标记提取纯文本，
 * 转成与标签等价的 .mermaid-wrap 服务端结构。
 */
hexo.extend.filter.register('after_post_render', function (data) {
  const decode = s =>
    s.replace(/&gt;/g, '>').replace(/&lt;/g, '<').replace(/&quot;/g, '"').replace(/&#39;/g, "'").replace(/&amp;/g, '&')

  const toWrap = rawText => {
    const escaped = rawText.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
    return '<div class="mermaid-wrap"><pre class="mermaid-src" data-config="{}" hidden>\n' + escaped + '\n  </pre></div>'
  }

  // 类名含 mermaid 词元的代码块（hljs mermaid / language-mermaid / mermaid）
  data.content = data.content.replace(
    /<pre><code class="[^"]*\bmermaid\b[^"]*"[^>]*>([\s\S]*?)<\/code><\/pre>/g,
    (match, inner) => toWrap(decode(inner.replace(/<[^>]+>/g, '')))
  )

  // 兜底：无类名但内容是 mermaid 语法的裸代码块
  data.content = data.content.replace(
    /<pre><code>([\s\S]*?)<\/code><\/pre>/g,
    (match, code) => {
      const decoded = decode(code)
      if (!/^\s*(graph|flowchart|sequenceDiagram|classDiagram|stateDiagram|erDiagram|journey|gantt|pie|mindmap|timeline|gitGraph|quadrantChart|requirementDiagram|C4Context)\b/.test(decoded)) {
        return match
      }
      return toWrap(decoded)
    }
  )
  return data
})
