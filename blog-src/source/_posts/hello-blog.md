---
title: 博客开张：用 Hexo + Fluid 搭一个自己的技术博客
date: 2026-12-22 20:00:00
categories:
  - 随笔
tags:
  - Hexo
  - GitHub Pages
  - 建站
---

博客终于搭起来了。记录一下这套站点的结构，方便以后回看，也方便想照着搭的朋友参考。

## 技术栈

- **Hexo 8**：把 Markdown 渲染成静态 HTML
- **Fluid 主题**：Material Design 风格，支持深色模式、文内搜索、归档/分类/标签
- **GitHub Actions**：每次 `git push` 自动构建并部署到 GitHub Pages
- **个人名片首页**：根路径是一张手写的 HTML 名片，博客挂在 `/blog/` 子路径

## 写文章的流程

1. 在 `blog-src` 目录执行 `npx hexo new post "文章标题"`
2. 编辑 `source/_posts/` 下生成的 Markdown 文件
3. 本地预览：`npx hexo clean; npx hexo server`
4. 推送到 GitHub，等一两分钟 Actions 跑完，线上就更新了

```c
/* 一个嵌入式工程师的自我修养 */
while (1) {
    write_blog();
    debug_firmware();
}
```

就这样，开张了。