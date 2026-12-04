// @ts-check
// Docusaurus 配置：文档专用模式（docs-only），站点即知识库本身
const config = {
  title: '个人知识库',
  tagline: 'Android · Linux · 深入底层的学习笔记',
  favicon: 'favicon.svg',

  // GitHub Pages 子路径：https://mypotota.github.io/base/
  url: 'https://mypotota.github.io',
  baseUrl: '/base/',

  onBrokenLinks: 'warn',
  onBrokenMarkdownLinks: 'warn',

  i18n: {
    defaultLocale: 'zh-CN',
    locales: ['zh-CN'],
  },

  presets: [
    [
      'classic',
      {
        docs: {
          routeBasePath: '/',
          sidebarPath: './sidebars.js',
          showLastUpdateTime: true,
          editUrl: 'https://github.com/mypotota/base/edit/main/docs/',
        },
        blog: false,
      },
    ],
  ],

  // 离线中文全文搜索（Pagefind 方案，支持中文分词）
  themes: [
    [
      require.resolve('@easyops-cn/docusaurus-search-local'),
      /** @type {import('@easyops-cn/docusaurus-search-local').PluginOptions} */
      ({
        hashed: true,
        language: ['zh', 'en'],
        docsRouteBasePath: '/',
        indexDocs: true,
        indexBlog: false,
      }),
    ],
  ],

  themeConfig: {
    navbar: {
      title: '📚 个人知识库',
      items: [
        { label: '首页', to: '/', position: 'left' },
        { label: 'Android', to: '/android/', position: 'left' },
        { label: 'Linux', to: '/linux/', position: 'left' },
        {
          href: 'https://github.com/mypotota/base',
          label: 'GitHub',
          position: 'right',
        },
      ],
    },
    footer: {
      style: 'dark',
      copyright: `Copyright © ${new Date().getFullYear()} mypotota · Built with Docusaurus`,
    },
  },
}

module.exports = config
