/**
 * 笔记互链修复器
 * 知识库笔记之间用相对 .md 链接互引（如 ../AOSP/xxx.md），
 * Hexo 渲染后这些链接指向不存在的 .md 路径。
 * 本过滤器在渲染后把它们改写为真实生成的 .html URL（含锚点保留与 URL 编码处理）。
 */
hexo.extend.filter.register('after_post_render', function (data) {
  const path = require('path')
  const sourceDir = this.config.source_dir
  const currentAbs = path.join(sourceDir, data.source)

  data.content = data.content.replace(
    /(<a[^>]+href=")([^"]+\.md)(#[^"]*)?(")/g,
    (match, prefix, href, hash, quote) => {
      try {
        // 解码 %xx，按当前页面所在目录解析相对路径
        const decoded = decodeURIComponent(href)
        const targetAbs = path.resolve(path.dirname(currentAbs), decoded)
        const rel = path.relative(sourceDir, targetAbs).replace(/\\/g, '/')
        if (rel.startsWith('..')) return match // 越出源目录，不动
        // 目标页的公开 URL：路径不变，.md → .html
        const encoded = rel
          .split('/')
          .map((seg) => encodeURIComponent(seg.replace(/\.md$/, '.html')))
          .join('/')
        return prefix + encoded + (hash || '') + quote
      } catch (e) {
        return match
      }
    }
  )
  return data
})
