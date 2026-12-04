import { defineConfig, type DefaultTheme } from 'vitepress'
import { pagefindPlugin, chineseSearchOptimize } from 'vitepress-plugin-pagefind'
import fs from 'node:fs'
import path from 'node:path'
import { fileURLToPath } from 'node:url'

/* ------------------------------------------------------------------ *
 *  路径基础
 * ------------------------------------------------------------------ */
const vitepressDir = path.dirname(fileURLToPath(import.meta.url)) // docs/.vitepress
const docsDir = path.dirname(vitepressDir) // docs/

/* ------------------------------------------------------------------ *
 *  标题提取：frontmatter title 优先，其次第一个 # 大标题，兜底文件名
 * ------------------------------------------------------------------ */
function readTitle(mdPath: string): string | null {
  try {
    const head = fs.readFileSync(mdPath, 'utf-8').slice(0, 6000)
    const fm = head.match(/^---\r?\n([\s\S]*?)\r?\n---/)
    if (fm) {
      const t = fm[1].match(/^title:\s*(.+)$/m)
      if (t) return t[1].trim().replace(/^["']|["']$/g, '')
    }
    for (const line of head.split('\n')) {
      const h1 = line.match(/^#\s+(.+)/)
      if (h1) return h1[1].trim()
    }
  } catch {
    /* 读不到就返回 null */
  }
  return null
}

/* ------------------------------------------------------------------ *
 *  排序：索引页 > 专题索引 > 编号章节 > 其余（中文自然序）
 * ------------------------------------------------------------------ */
const INDEX_HINTS = ['index.md', 'README.md', '专题索引.md']
function compareNames(a: string, b: string): number {
  const pa = INDEX_HINTS.indexOf(a)
  const pb = INDEX_HINTS.indexOf(b)
  if (pa !== -1 || pb !== -1) {
    if (pa === -1) return 1
    if (pb === -1) return -1
    return pa - pb
  }
  return a.localeCompare(b, 'zh-Hans-CN', { numeric: true })
}

/* 目录展示顺序提示（不在表内的按中文自然序） */
const DIR_ORDER: Record<string, string[]> = {
  android: ['课程', 'AOSP', '设备'],
  AOSP: ['Android-8.1', 'Android-10'],
}

function compareDirNames(dir: string, a: string, b: string): number {
  const order = DIR_ORDER[dir]
  if (order) {
    const ia = order.indexOf(a)
    const ib = order.indexOf(b)
    if (ia !== -1 || ib !== -1) {
      if (ia === -1) return 1
      if (ib === -1) return -1
      return ia - ib
    }
  }
  return a.localeCompare(b, 'zh-Hans-CN', { numeric: true })
}

/* ------------------------------------------------------------------ *
 *  递归生成侧边栏
 * ------------------------------------------------------------------ */
function toLink(relDir: string, file: string): string {
  const clean = file === 'README.md' ? '' : file.replace(/\.md$/, '')
  const url = '/' + (relDir ? relDir + '/' : '') + clean
  return encodeURI(url.endsWith('/') ? url : url)
}

function buildDirSidebar(absDir: string, relDir: string, depth: number): DefaultTheme.SidebarItem[] {
  const entries = fs
    .readdirSync(absDir, { withFileTypes: true })
    .filter((e) => !e.name.startsWith('.'))
  const subDirs = entries.filter((e) => e.isDirectory()).map((e) => e.name)
  const mdFiles = entries.filter((e) => e.isFile() && e.name.endsWith('.md')).map((e) => e.name)

  const hasReadme = mdFiles.includes('README.md')
  const dirTitle =
    (hasReadme ? readTitle(path.join(absDir, 'README.md')) : null) ??
    (mdFiles.includes('专题索引.md')
      ? readTitle(path.join(absDir, '专题索引.md'))
      : null) ??
    path.basename(absDir)

  // 普通文件条目（README 单独处理）
  const fileItems: DefaultTheme.SidebarItem[] = mdFiles
    .filter((f) => f !== 'README.md')
    .sort((a, b) => compareNames(a, b))
    .map((f) => ({
      text: readTitle(path.join(absDir, f)) ?? f.replace(/\.md$/, ''),
      link: toLink(relDir, f),
    }))

  // 子目录 → 递归构建，若子目录自带 README 会得到一个带链接的组
  const childGroups: DefaultTheme.SidebarItem[] = []
  for (const d of subDirs.sort((a, b) => compareDirNames(path.basename(absDir), a, b))) {
    const childAbs = path.join(absDir, d)
    const childRel = relDir ? relDir + '/' + d : d
    const childItems = buildDirSidebar(childAbs, childRel, depth + 1)
    if (childItems.length === 0) continue
    const existingGroup = childItems[0]?.items !== undefined ? childItems.shift() : null
    childGroups.push({
      text: existingGroup?.text ?? d,
      link: existingGroup?.link,
      collapsed: true,
      items: existingGroup ? [existingGroup, ...childItems] : childItems,
    })
  }

  // 目录内有 README.md 时，整组收拢为一个带链接的分组
  if (hasReadme) {
    return [
      {
        text: dirTitle,
        link: toLink(relDir, 'README.md'),
        collapsed: depth >= 1,
        items: [...fileItems, ...childGroups],
      },
    ]
  }

  return [...fileItems, ...childGroups]
}

function sectionSidebar(section: string): DefaultTheme.SidebarItem[] {
  const abs = path.join(docsDir, section)
  if (!fs.existsSync(abs)) return []
  return buildDirSidebar(abs, section, 0)
}

/* ------------------------------------------------------------------ *
 *  README.md → 目录首页 的重写映射（两种路径基准都注册，哪种生效用哪种）
 * ------------------------------------------------------------------ */
function collectReadmeRewrites(): Record<string, string> {
  const rewrites: Record<string, string> = {}
  const walk = (dir: string) => {
    for (const e of fs.readdirSync(dir, { withFileTypes: true })) {
      if (e.name.startsWith('.')) continue
      const abs = path.join(dir, e.name)
      if (e.isDirectory()) walk(abs)
      else if (e.name === 'README.md') {
        const relFromDocs = path.relative(docsDir, abs).replace(/\\/g, '/')
        const relFromRoot = 'docs/' + relFromDocs
        const target = relFromDocs.replace(/README\.md$/, 'index.md')
        // 笔记里的链接可能带 URL 编码（如 %20 空格），四种键形都注册
        const encDocs = encodeURI(relFromDocs)
        rewrites[relFromRoot] = target
        rewrites[relFromDocs] = target
        rewrites['docs/' + encDocs] = target
        rewrites[encDocs] = target
      }
    }
  }
  walk(docsDir)
  return rewrites
}

/* ------------------------------------------------------------------ *
 *  markdown-it 核心规则：把内部链接中的 README.md 改写为 index.md
 *  （VitePress 的 normalizeHref 不查 rewrites 表，必须提前改写，
 *   之后它会把 index.md 规范化为干净的目录 URL）
 * ------------------------------------------------------------------ */
function rewriteReadmeLinks(md: any) {
  md.core.ruler.after('inline', 'readme_to_index', (state: any) => {
    const walk = (tokens: any[]) => {
      for (const t of tokens) {
        if (t.type === 'inline' && Array.isArray(t.children)) walk(t.children)
        if (t.type === 'link_open') {
          const href: string | null = t.attrGet('href')
          if (href && !/^(https?:|mailto:|chatgpt-conversation:)/i.test(href) && /README\.md/i.test(href)) {
            t.attrSet('href', href.replace(/README\.md(\?|#|)$/i, 'index.md$1'))
          }
        }
      }
    }
    walk(state.tokens)
  })
}

/* ------------------------------------------------------------------ *
 *  站点配置
 * ------------------------------------------------------------------ */
export default defineConfig({
  lang: 'zh-cn',
  title: '个人知识库',
  description: 'Android / AOSP / Linux 深入底层的学习笔记：课程讲义、源码实战与真机排障记录',

  base: '/base/',
  ignoreDeadLinks: true,

  head: [
    ['link', { rel: 'icon', type: 'image/svg+xml', href: '/base/favicon.svg' }],
    ['meta', { name: 'theme-color', content: '#0a84ff' }],
  ],

  rewrites: collectReadmeRewrites(),

  markdown: {
    config(md) {
      rewriteReadmeLinks(md)
    },
  },

  themeConfig: {
    nav: [
      { text: '🏠 首页', link: '/' },
      { text: 'Android', link: '/android/' },
      { text: 'Linux', link: '/linux/' },
    ],

    sidebar: {
      '/android/': sectionSidebar('android'),
      '/linux/': sectionSidebar('linux'),
    },

    socialLinks: [{ icon: 'github', link: 'https://github.com/mypotota/base' }],

    lastUpdated: { text: '最后更新' },

    outline: { label: '本页目录', level: [2, 3] },

    docFooter: { prev: '上一页', next: '下一页' },
    returnToTopLabel: '回到顶部',
    sidebarMenuLabel: '菜单',
    darkModeSwitchLabel: '外观',
    lightModeSwitchTitle: '切换到浅色模式',
    darkModeSwitchTitle: '切换到深色模式',

    editLink: {
      pattern: 'https://github.com/mypotota/base/edit/main/docs/:path',
      text: '在 GitHub 上编辑此页',
    },

    footer: {
      message: '液态玻璃 · Liquid Glass 风格知识库',
      copyright: '© 2026 mypotota',
    },
  },

  vite: {
    plugins: [
      pagefindPlugin({
        customSearchQuery: chineseSearchOptimize,
        btnPlaceholder: '搜索',
        placeholder: '搜索笔记…',
        emptyText: '没有找到相关内容',
        heading: '共 {{searchResult}} 条结果',
        excludeSelector: ['img', 'a.header-anchor'],
      }),
    ],
  },
})
