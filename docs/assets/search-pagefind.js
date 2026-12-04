/**
 * Pagefind 中文搜索 × Material for MkDocs 集成
 * 原理：Material 免费版搜索对中文无分词支持（CJK 长串无法部分匹配），
 * 此脚本把 Pagefind UI 挂载进 Material 的搜索弹窗，外观与主题融合。
 */
(function () {
  'use strict'

  // 根据本脚本自身路径推断站点根（兼容 /base/ 子路径与本地根路径）
  var scripts = document.querySelectorAll('script[src*="search-pagefind.js"]')
  var src = scripts[scripts.length - 1].getAttribute('src')
  var baseUrl = src.replace(/assets\/search-pagefind\.js.*$/, '')
  var pagefindBase = baseUrl + 'pagefind/'

  function loadCss(href) {
    if (document.querySelector('link[href="' + href + '"]')) return
    var link = document.createElement('link')
    link.rel = 'stylesheet'
    link.href = href
    document.head.appendChild(link)
  }

  function mount() {
    var inner = document.querySelector('.md-search__inner')
    if (!inner || document.getElementById('pagefind-ui')) return

    loadCss(pagefindBase + 'pagefind-ui.css')

    var box = document.createElement('div')
    box.id = 'pagefind-ui'
    inner.appendChild(box)

    new PagefindUI({
      element: '#pagefind-ui',
      basePath: pagefindBase,
      showImages: false,
      showSubResults: true,
      translations: {
        placeholder: '搜索笔记…',
        clear_search: '清空',
        load_more: '加载更多结果',
        search_label: '搜索',
        zero_results: '没有找到「[QUERY]」相关内容',
        many_results: '「[QUERY]」共 [COUNT] 条结果',
        one_result: '「[QUERY]」共 [COUNT] 条结果',
        searching: '搜索中…',
      },
    })

    // 弹窗打开时自动聚焦 Pagefind 输入框
    var checkbox = document.getElementById('__search')
    if (checkbox) {
      checkbox.addEventListener('change', function () {
        if (checkbox.checked) {
          setTimeout(function () {
            var input = document.querySelector('.pagefind-ui__search-input')
            if (input) input.focus()
          }, 120)
        }
      })
    }
  }

  function loadUi(cb) {
    var s = document.createElement('script')
    s.src = pagefindBase + 'pagefind-ui.js'
    s.onload = cb
    document.head.appendChild(s)
  }

  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', function () {
      loadUi(mount)
    })
  } else {
    loadUi(mount)
  }
})()
