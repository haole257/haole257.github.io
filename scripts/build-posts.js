// 从 blog-src/source/_posts/*.md 生成 blog-static/posts-data.js
// 供 stardust-blog 静态模板的文章列表页、文章详情页和首页使用。
// 用法：node scripts/build-posts.js
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { createRequire } from 'node:module';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const root = path.resolve(__dirname, '..');
const postsDir = path.join(root, 'blog-src', 'source', '_posts');
const outFile = path.join(root, 'blog-static', 'posts-data.js');

const require = createRequire(path.join(root, 'blog-src', 'package.json'));
const { marked } = require('marked');

marked.setOptions({ gfm: true, breaks: true });

const CATEGORY_MAP = {
  tech: { cat: 'tech', tag: '💻 技术', cc: 'cat-tech', cv: '🚀' },
  life: { cat: 'life', tag: '🌈 生活', cc: 'cat-life', cv: '🧘' },
  anime: { cat: 'anime', tag: '🎬 动漫', cc: 'cat-anime', cv: '🌌' },
  design: { cat: 'design', tag: '🎨 设计', cc: 'cat-design', cv: '✨' },
  thought: { cat: 'thought', tag: '💭 随笔', cc: 'cat-thought', cv: '🌿' },
  travel: { cat: 'travel', tag: '✈️ 旅行', cc: 'cat-travel', cv: '🗾' },
};

// 根据文件名给文章配一个封面 emoji
const EMOJI_BY_KEYWORD = [
  ['battery', '🔋'], ['coffee', '☕'], ['embedded', '🔧'], ['express', '📦'],
  ['friday', '🎉'], ['gym', '🏋️'], ['hairline', '💇'], ['health', '🏥'],
  ['lunch', '🍱'], ['meeting', '📋'], ['monday', '😴'], ['neighbor', '🔊'],
  ['ac-temperature', '❄️'], ['printer', '🖨️'], ['requirement', '📝'],
  ['smart-home', '🏠'], ['wechat', '💬'], ['winter-solstice', '🥟'],
  ['year-end', '🚩'], ['hello-hexo', '👋'], ['first-week', '⚙️'], ['second-week', '🚀'],
];

function parseFrontMatter(raw) {
  const text = raw.replace(/^\uFEFF/, '');
  const m = text.match(/^---\s*\r?\n([\s\S]*?)\r?\n---\s*\r?\n?/);
  if (!m) return { meta: {}, body: text };
  const meta = {};
  for (const line of m[1].split(/\r?\n/)) {
    const kv = line.match(/^([\w-]+):\s*(.*)$/);
    if (!kv) continue;
    const key = kv[1];
    let val = kv[2].trim();
    if (val.startsWith('[') && val.endsWith(']')) {
      val = val.slice(1, -1).split(',').map((s) => s.trim().replace(/^['"]|['"]$/g, '')).filter(Boolean);
    } else {
      val = val.replace(/^['"]|['"]$/g, '');
    }
    meta[key] = val;
  }
  return { meta, body: text.slice(m[0].length).trim() };
}

function stripMarkdown(s) {
  return s
    .replace(/```[\s\S]*?```/g, ' ')
    .replace(/`([^`]+)`/g, '$1')
    .replace(/!\[[^\]]*\]\([^)]*\)/g, ' ')
    .replace(/\[([^\]]+)\]\([^)]*\)/g, '$1')
    .replace(/^#{1,6}\s+/gm, '')
    .replace(/^>\s?/gm, '')
    .replace(/[*_~]{1,3}/g, '')
    .replace(/^\s*[-*+]\s+/gm, '')
    .replace(/^\s*\d+\.\s+/gm, '')
    .replace(/\s+/g, ' ')
    .trim();
}

function makeExcerpt(body) {
  const blocks = body.split(/\r?\n\s*\r?\n/);
  for (const block of blocks) {
    const t = block.trim();
    if (!t || t.startsWith('#') || t.startsWith('```') || t.startsWith('>') || /^!\[/.test(t)) continue;
    const plain = stripMarkdown(t);
    if (plain && plain.length >= 30) return plain.length > 72 ? plain.slice(0, 72) + '…' : plain;
  }
  return '';
}

function readMinutes(body) {
  const plain = stripMarkdown(body);
  const cjk = (plain.match(/[\u4e00-\u9fff]/g) || []).length;
  const words = (plain.replace(/[\u4e00-\u9fff]/g, ' ').match(/[A-Za-z0-9]+/g) || []).length;
  return Math.max(2, Math.round((cjk + words * 2) / 320));
}

function pickCategory(meta, slug) {
  const first = Array.isArray(meta.categories) ? meta.categories[0] : meta.categories;
  const raw = String(first || '') + ' ' + (Array.isArray(meta.tags) ? meta.tags.join(' ') : meta.tags || '');
  const slugL = slug.toLowerCase();
  if (/(技术|技术笔记|Tech|工具|Hexo|GitHub)/i.test(raw)) return 'tech';
  if (/(生活|日常)/.test(raw) && !/随笔/.test(raw)) return 'life';
  if (/随笔/.test(raw)) return 'thought';
  if (/hello-hexo|github-actions|embedded/.test(slugL)) return 'tech';
  return 'thought';
}

function pickEmoji(slug, cat) {
  const lower = slug.toLowerCase();
  for (const [kw, emoji] of EMOJI_BY_KEYWORD) {
    if (lower.includes(kw)) return emoji;
  }
  return CATEGORY_MAP[cat] ? CATEGORY_MAP[cat].cv : '📝';
}

const files = fs.existsSync(postsDir)
  ? fs.readdirSync(postsDir).filter((f) => f.endsWith('.md'))
  : [];

const parsed = files.map((file) => {
  const raw = fs.readFileSync(path.join(postsDir, file), 'utf8');
  const { meta, body } = parseFrontMatter(raw);
  const slug = file.replace(/\.md$/, '');
  const dateStr = String(meta.date || '').slice(0, 10) || '1970-01-01';
  const cat = pickCategory(meta, slug);
  const catInfo = CATEGORY_MAP[cat] || CATEGORY_MAP.thought;
  const title = String(meta.title || slug).trim();
  const contentHtml = marked.parse(body);
  return {
    slug,
    date: dateStr,
    title,
    excerpt: makeExcerpt(body) || title,
    cat: catInfo.cat,
    tag: catInfo.tag,
    cc: catInfo.cc,
    cv: pickEmoji(slug, catInfo.cat),
    rt: readMinutes(body) + ' min',
    contentHtml,
  };
});

// 按日期升序分配稳定 id（新文章只会追加 id，不影响旧链接）
parsed.sort((a, b) => (a.date === b.date ? a.slug.localeCompare(b.slug) : a.date.localeCompare(b.date)));
parsed.forEach((p, i) => { p.id = i + 1; });

// 输出时按日期倒序，最新文章排最前
const posts = parsed.slice().reverse().map((p) => ({
  id: p.id,
  title: p.title,
  excerpt: p.excerpt,
  date: p.date,
  cat: p.cat,
  tag: p.tag,
  cc: p.cc,
  cv: p.cv,
  rt: p.rt,
  contentHtml: p.contentHtml,
}));

const banner = '// 本文件由 scripts/build-posts.js 自动生成，请勿手工编辑。\n' +
  '// 数据来源：blog-src/source/_posts/*.md\n';
fs.writeFileSync(outFile, banner + 'window.STARDUST_POSTS = ' + JSON.stringify(posts, null, 2) + ';\n', 'utf8');
console.log(`[build-posts] 已生成 ${path.relative(root, outFile)}，共 ${posts.length} 篇文章`);