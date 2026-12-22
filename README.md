# haole257.github.io

个人主页 + Hexo 博客（Fluid 主题），推送到 `main` 后由 GitHub Actions 自动部署到 GitHub Pages。

## 目录结构

| 路径 | 说明 |
| --- | --- |
| `index.html` | 根路径的个人名片页（手写 HTML） |
| `blog-src/` | Hexo 博客工程 |
| `blog-src/source/_posts/` | 博客文章（Markdown） |
| `blog-src/_config.yml` | Hexo 站点配置 |
| `blog-src/_config.fluid.yml` | Fluid 主题配置 |
| `.github/workflows/deploy.yml` | 自动构建并部署到 GitHub Pages |

## 写新文章

```powershell
cd blog-src
npx hexo new post "文章标题"
# 编辑 source/_posts/文章标题.md
npx hexo clean; npx hexo server   # 本地预览 http://localhost:4000/blog/
```

## 发布

```powershell
git add .
git commit -m "new post"
git push origin main
```

推送后到仓库的 **Actions** 页看部署进度，变绿后访问：
- 主页：https://haole257.github.io/
- 博客：https://haole257.github.io/blog/

> 首次部署前需在仓库 **Settings → Pages → Build and deployment → Source** 选择 **GitHub Actions**。