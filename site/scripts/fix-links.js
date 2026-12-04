/**
 * 笔记互链修复器
 * 知识库笔记之间用相对 .md 链接互引（如 ../AOSP/xxx.md），
 * Hexo 渲染后这些链接指向不存在的 .md 路径。
 *
 * 改写策略：
 *   1. 跳过已是绝对路径 / 锚点 / 外链的 href
 *   2. 依次按「当前笔记所在目录」「源目录根」解析候选目标，必须真实存在才改写
 *   3. 输出 <config.root> 开头的根绝对 URL（浏览器在任何页面下都能正确解析）
 */
hexo.extend.filter.register('after_post_render', function (data) {
  const fs = require('fs')
  const path = require('path')
  const sourceDir = path.resolve(this.config.source_dir)
  const urlRoot = this.config.root || '/'
  const currentAbs = path.resolve(sourceDir, data.source)

  data.content = data.content.replace(
    /(<a[^>]+href=")([^"]+\.md)(#[^"]*)?(")/g,
    (match, prefix, href, hash, quote) => {
      try {
        const decoded = decodeURIComponent(href)
        // 已经是根绝对 / 锚点 / 外链，不动（防止二次处理）
        if (decoded.startsWith('/') || /^(https?:|mailto:|#)/i.test(decoded)) return match

        const candidates = [
          path.resolve(path.dirname(currentAbs), decoded),
          path.resolve(sourceDir, decoded),
        ]
        let target = null
        for (const c of candidates) {
          if (fs.existsSync(c) && c.endsWith('.md')) {
            target = c
            break
          }
        }
        if (!target) return match // 找不到目标，保留原样

        const rel = path.relative(sourceDir, target).replace(/\\/g, '/')
        const encoded = rel
          .split('/')
          .map((seg) => encodeURIComponent(seg.replace(/\.md$/, '.html')))
          .join('/')
        return prefix + urlRoot + encoded + (hash || '') + quote
      } catch (e) {
        return match
      }
    }
  )
  return data
})
