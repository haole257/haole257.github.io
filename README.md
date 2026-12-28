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
| `Java Web/` | 电影票在线购票系统「烧冻鸡翅观影」（Vue 3 + Spring Boot 3 + MySQL 8，独立运行，不随 Pages 部署） |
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

## Java Web 电影票项目

`Java Web/` 是独立的电影票在线购票系统，需在本机运行（GitHub Pages 只托管静态页，不包含它）：

- 部署步骤与说明：`Java Web/docs/部署文档.md`
- 一键启动：`Java Web/start.bat`（生产模式）/ `Java Web/start.bat dev`（开发模式）
- 本机需安装 JDK 17、Maven、MySQL 8、Nginx；脚本默认在 `D:\DevTools\...` 查找这些工具，若已配置系统环境变量（`JAVA_HOME`、`MAVEN_HOME`、`NGINX`）则优先使用环境变量
- 启动后访问 `http://127.0.0.1`，测试账号：用户 `zhangsan / 123456`，管理员 `admin / Admin@123`