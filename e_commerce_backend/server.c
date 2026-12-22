/*
 * 极客选品 · C 语言后端 (zero dependency)
 * ------------------------------------------------------------
 * 编译:
 *   Windows (MSYS2/MinGW): gcc -O2 -Wall -o server.exe server.c -lws2_32
 *   Linux/macOS:           gcc -O2 -Wall -o server server.c
 *
 * 运行:
 *   ./server --host 0.0.0.0 --port 8080
 *
 * API:
 *   GET    /api/health
 *   GET    /api/products
 *   POST   /api/auth/register   {"account":"...","password":"..."}
 *   POST   /api/auth/login      {"account":"...","password":"..."}
 *   GET    /api/auth/me         Authorization: Bearer <token>
 *   GET    /api/cart            Authorization: Bearer <token>
 *   POST   /api/cart            {"id":"p1","delta":1}   Authorization: Bearer <token>
 *   DELETE /api/cart?id=p1      Authorization: Bearer <token>
 *   POST   /api/checkout        Authorization: Bearer <token>
 *
 * 数据文件: data/users.txt, data/carts.txt
 * 前端部署地址: https://dlp-sys.github.io/e_commerce_website-src/
 */

#ifdef _WIN32
  #include <winsock2.h>
  #include <ws2tcpip.h>
  #include <direct.h>
  #pragma comment(lib, "ws2_32.lib")
  #define CLOSE_SOCK(s) closesocket(s)
  #define str_cmp_ci _stricmp
  #define str_ncmp_ci _strnicmp
  typedef SOCKET sock_t;
#else
  #include <sys/socket.h>
  #include <netinet/in.h>
  #include <arpa/inet.h>
  #include <unistd.h>
  #include <sys/stat.h>
  #include <signal.h>
  #include <strings.h>
  #define CLOSE_SOCK(s) close(s)
  #define str_cmp_ci strcasecmp
  #define str_ncmp_ci strncasecmp
  typedef int sock_t;
#endif

#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <stdint.h>
#include <time.h>
#include <ctype.h>

/* ------------------------------ 商品数据 ------------------------------ */

typedef struct {
    const char *id;
    const char *name;
    const char *desc;
    const char *image;
    const char *category;
    const char *badge;
    const char *badge_type;
    int price;
    int old_price;
    int sales;
} Product;

static const Product PRODUCTS[] = {
    {"p1","星曜 X7 Pro 智能手机","2K 高刷屏 · 旗舰三摄 · 5000mAh 大电池","assets/product-phone.png","phone","热卖","hot",3299,3699,2841},
    {"p2","静界 ANC 头戴式降噪耳机","主动降噪 · 40 小时续航 · 空间音频","assets/product-headphones.png","audio","直降 200","",899,1099,5320},
    {"p3","轻翼 Air 14 超薄笔记本","1.2kg 轻薄机身 · 2.8K 屏 · 全天续航","assets/product-laptop.png","computer","新品","new",5699,6299,1260},
    {"p4","脉动 S2 智能运动手表","血氧心率监测 · 100+ 运动模式 · 防水","assets/product-watch.png","wearable","热卖","hot",799,999,3672},
    {"p5","机械师 K87 无线机械键盘","客制化轴体 · 三模连接 · RGB 背光","assets/product-keyboard.png","accessory","限时价","",429,559,4180},
    {"p6","光影 M1 微单相机","2400 万像素 · 4K 视频 · 五轴防抖","assets/product-camera.png","camera","新品","new",4299,4699,856},
    {"p7","星曜 X7 标准版 智能手机","6.7 英寸护眼屏 · 大电池 · 影像增强","assets/product-phone.png","phone","直降 300","",2699,2999,1905},
    {"p8","静界 Lite 真无线蓝牙耳机","轻盈入耳 · 低延迟 · 通话降噪","assets/product-headphones.png","audio","新人价","",399,499,6210}
};
#define PRODUCT_COUNT ((int)(sizeof(PRODUCTS) / sizeof(PRODUCTS[0])))

static const Product *find_product(const char *id) {
    int i;
    for (i = 0; i < PRODUCT_COUNT; i++) {
        if (strcmp(PRODUCTS[i].id, id) == 0) return &PRODUCTS[i];
    }
    return NULL;
}

/* ------------------------------ 数据结构 ------------------------------ */

#define MAX_USERS  256
#define MAX_CARTS  256
#define MAX_TOKENS 128
#define ACC_LEN 64
#define HASH_LEN 16
#define NAME_LEN 64
#define PHONE_LEN 32
#define ITEMS_LEN 512
#define TOKEN_LEN 64

typedef struct { char account[ACC_LEN]; char hash[HASH_LEN]; char name[NAME_LEN]; char phone[PHONE_LEN]; } User;
typedef struct { char account[ACC_LEN]; char items[ITEMS_LEN]; } Cart;
typedef struct { char token[TOKEN_LEN]; char account[ACC_LEN]; time_t exp; } Token;

static User  g_users[MAX_USERS];
static int   g_user_count = 0;
static Cart  g_carts[MAX_CARTS];
static int   g_cart_count = 0;
static Token g_tokens[MAX_TOKENS];
static int   g_token_count = 0;

/* 与前端 hashPassword 一致的 djb2 */
static uint32_t hash_password(const char *s) {
    uint32_t h = 5381;
    const unsigned char *p = (const unsigned char *)s;
    while (*p) { h = ((h << 5) + h) + *p++; }
    return h;
}
static void hash_to_str(const char *password, char *out, size_t cap) {
    snprintf(out, cap, "%x", hash_password(password));
}

static User *find_user(const char *account) {
    int i;
    for (i = 0; i < g_user_count; i++) {
        if (str_cmp_ci(g_users[i].account, account) == 0) return &g_users[i];
    }
    return NULL;
}

static Token *find_token(const char *token) {
    int i;
    if (!token || !*token) return NULL;
    for (i = 0; i < g_token_count; i++) {
        if (strcmp(g_tokens[i].token, token) == 0) {
            if (g_tokens[i].exp < time(NULL)) return NULL;
            return &g_tokens[i];
        }
    }
    return NULL;
}

static void new_token(const char *account, char *out, size_t cap) {
    snprintf(out, cap, "%08x%08x", (unsigned)time(NULL), (unsigned)rand());
    if (g_token_count >= MAX_TOKENS) {
        memmove(g_tokens, g_tokens + 1, (size_t)(MAX_TOKENS - 1) * sizeof(Token));
        g_token_count = MAX_TOKENS - 1;
    }
    strncpy(g_tokens[g_token_count].token, out, TOKEN_LEN - 1);
    strncpy(g_tokens[g_token_count].account, account, ACC_LEN - 1);
    g_tokens[g_token_count].token[TOKEN_LEN - 1] = 0;
    g_tokens[g_token_count].account[ACC_LEN - 1] = 0;
    g_tokens[g_token_count].exp = time(NULL) + 7 * 24 * 3600;
    g_token_count++;
}

/* ------------------------------ 数据持久化 ------------------------------ */

static void ensure_data_dir(void) {
#ifdef _WIN32
    _mkdir("data");
#else
    mkdir("data", 0755);
#endif
}

static void save_users(void) {
    FILE *f = fopen("data/users.txt", "w");
    int i;
    if (!f) return;
    for (i = 0; i < g_user_count; i++) {
        fprintf(f, "%s|%s|%s|%s\n", g_users[i].account, g_users[i].hash, g_users[i].name, g_users[i].phone);
    }
    fclose(f);
}

static void load_users(void) {
    FILE *f;
    char line[512];
    ensure_data_dir();
    f = fopen("data/users.txt", "r");
    if (f) {
        while (fgets(line, sizeof line, f) && g_user_count < MAX_USERS) {
            char a[ACC_LEN] = {0}, h[HASH_LEN] = {0}, n[NAME_LEN] = {0}, p[PHONE_LEN] = {0};
            char *p1, *p2, *p3, *nl;
            nl = strchr(line, '\n'); if (nl) *nl = 0;
            p1 = strchr(line, '|'); if (!p1) continue;
            *p1++ = 0;
            p2 = strchr(p1, '|'); if (!p2) continue;
            *p2++ = 0;
            p3 = strchr(p2, '|'); if (p3) *p3++ = 0;
            strncpy(a, line, ACC_LEN - 1);
            strncpy(h, p1, HASH_LEN - 1);
            strncpy(n, p2, NAME_LEN - 1);
            if (p3) strncpy(p, p3, PHONE_LEN - 1);
            strncpy(g_users[g_user_count].account, a, ACC_LEN - 1);
            strncpy(g_users[g_user_count].hash, h, HASH_LEN - 1);
            strncpy(g_users[g_user_count].name, n, NAME_LEN - 1);
            strncpy(g_users[g_user_count].phone, p, PHONE_LEN - 1);
            g_user_count++;
        }
        fclose(f);
    }
    if (g_user_count == 0) {
        User *u = &g_users[g_user_count++];
        strcpy(u->account, "demo");
        hash_to_str("123456", u->hash, sizeof u->hash);
        strcpy(u->name, "体验用户");
        strcpy(u->phone, "13800000000");
        save_users();
    }
}

static void save_carts(void) {
    FILE *f = fopen("data/carts.txt", "w");
    int i;
    if (!f) return;
    for (i = 0; i < g_cart_count; i++) {
        fprintf(f, "%s|%s\n", g_carts[i].account, g_carts[i].items);
    }
    fclose(f);
}

static void load_carts(void) {
    FILE *f = fopen("data/carts.txt", "r");
    char line[1024];
    if (!f) return;
    while (fgets(line, sizeof line, f) && g_cart_count < MAX_CARTS) {
        char *sep = strchr(line, '|');
        char *nl = strchr(line, '\n');
        if (nl) *nl = 0;
        if (!sep) continue;
        *sep++ = 0;
        strncpy(g_carts[g_cart_count].account, line, ACC_LEN - 1);
        strncpy(g_carts[g_cart_count].items, sep, ITEMS_LEN - 1);
        g_cart_count++;
    }
    fclose(f);
}

static Cart *get_cart(const char *account, int create) {
    int i;
    for (i = 0; i < g_cart_count; i++) {
        if (strcmp(g_carts[i].account, account) == 0) return &g_carts[i];
    }
    if (!create || g_cart_count >= MAX_CARTS) return NULL;
    strcpy(g_carts[g_cart_count].account, account);
    g_carts[g_cart_count].items[0] = 0;
    return &g_carts[g_cart_count++];
}

/* 修改购物车：delta>0 增加，delta<0 减少，delta==0 删除 */
static void cart_change(Cart *c, const char *id, int delta) {
    char buf[ITEMS_LEN];
    const char *p = c->items;
    int found = 0;
    buf[0] = 0;
    while (*p) {
        char pid[32] = {0};
        int qty = 0;
        const char *comma = strchr(p, ',');
        size_t seg_len = comma ? (size_t)(comma - p) : strlen(p);
        char seg[64];
        if (seg_len >= sizeof seg) seg_len = sizeof seg - 1;
        memcpy(seg, p, seg_len); seg[seg_len] = 0;
        if (sscanf(seg, "%31[^:]:%d", pid, &qty) == 2) {
            if (strcmp(pid, id) == 0) {
                found = 1;
                qty += delta;
            }
            if (qty > 0 && *buf != 0) strcat(buf, ",");
            if (qty > 0) {
                char add[64];
                snprintf(add, sizeof add, "%s:%d", pid, qty);
                strcat(buf, add);
            }
        }
        if (!comma) break;
        p = comma + 1;
    }
    if (!found && delta > 0) {
        char add[64];
        snprintf(add, sizeof add, "%s%s:%d", *buf ? "," : "", id, delta);
        strcat(buf, add);
    }
    strncpy(c->items, buf, ITEMS_LEN - 1);
    c->items[ITEMS_LEN - 1] = 0;
    save_carts();
}

/* ------------------------------ JSON 工具 ------------------------------ */

static const char *skip_ws(const char *p) {
    while (*p && isspace((unsigned char)*p)) p++;
    return p;
}

static int json_get_string(const char *json, const char *key, char *out, size_t cap) {
    char needle[128];
    const char *p;
    size_t n = 0;
    if (!json || !key || !out || cap == 0) return 0;
    snprintf(needle, sizeof needle, "\"%s\"", key);
    p = strstr(json, needle);
    if (!p) return 0;
    p = skip_ws(p + strlen(needle));
    if (*p != ':') return 0;
    p = skip_ws(p + 1);
    if (*p != '"') return 0;
    p++;
    while (*p && *p != '"' && n + 1 < cap) {
        if (*p == '\\' && p[1]) p++;
        out[n++] = *p++;
    }
    out[n] = 0;
    return 1;
}

static int json_get_int(const char *json, const char *key, int *out) {
    char needle[128];
    const char *p;
    if (!json || !key || !out) return 0;
    snprintf(needle, sizeof needle, "\"%s\"", key);
    p = strstr(json, needle);
    if (!p) return 0;
    p = skip_ws(p + strlen(needle));
    if (*p != ':') return 0;
    p = skip_ws(p + 1);
    if (!isdigit((unsigned char)*p) && *p != '-') return 0;
    *out = (int)strtol(p, NULL, 10);
    return 1;
}

static void json_escape(const char *s, char *out, size_t cap) {
    size_t n = 0;
    if (!s) { if (cap) out[0] = 0; return; }
    while (*s && n + 6 < cap) {
        unsigned char c = (unsigned char)*s++;
        if (c == '"' || c == '\\') { out[n++] = '\\'; out[n++] = (char)c; }
        else if (c < 32) { n += (size_t)snprintf(out + n, cap - n, "\\u%04x", c); }
        else out[n++] = (char)c;
    }
    out[n] = 0;
}

/* ------------------------------ HTTP 基础 ------------------------------ */

static void send_all(sock_t s, const char *buf, size_t len) {
    while (len > 0) {
        int n = send(s, buf, (int)len, 0);
        if (n <= 0) break;
        buf += n;
        len -= (size_t)n;
    }
}

static void respond(sock_t s, int code, const char *reason, const char *body) {
    char header[1024];
    int body_len = (int)strlen(body);
    snprintf(header, sizeof header,
        "HTTP/1.1 %d %s\r\n"
        "Content-Type: application/json; charset=utf-8\r\n"
        "Content-Length: %d\r\n"
        "Access-Control-Allow-Origin: *\r\n"
        "Access-Control-Allow-Methods: GET, POST, DELETE, OPTIONS\r\n"
        "Access-Control-Allow-Headers: Content-Type, Authorization\r\n"
        "Access-Control-Max-Age: 86400\r\n"
        "Cache-Control: no-store\r\n"
        "Connection: close\r\n\r\n",
        code, reason, body_len);
    send_all(s, header, strlen(header));
    send_all(s, body, (size_t)body_len);
}

static void respond_json(sock_t s, int code, const char *reason, const char *json) {
    respond(s, code, reason, json);
}

typedef struct {
    char method[16];
    char path[512];
    char query[256];
    char auth[512];
    char body[16384];
} Request;

static int read_request(sock_t s, Request *req) {
    char buf[16384];
    size_t used = 0;
    int header_end = -1;
    int content_length = 0;
    char saved;
    char *p;
    const char *hp;

    memset(req, 0, sizeof *req);
    while (used < sizeof buf - 1) {
        int n = recv(s, buf + used, (int)(sizeof buf - 1 - used), 0);
        if (n <= 0) break;
        used += (size_t)n;
        buf[used] = 0;
        p = strstr(buf, "\r\n\r\n");
        if (p) { header_end = (int)(p - buf + 4); break; }
    }
    if (header_end < 0) return 0;

    saved = buf[header_end];
    buf[header_end] = 0;
    if (sscanf(buf, "%15s %511s", req->method, req->path) < 2) return 0;
    p = strchr(req->path, '?');
    if (p) { *p = 0; strncpy(req->query, p + 1, sizeof req->query - 1); }

    hp = strstr(buf, "Content-Length:");
    if (hp) content_length = atoi(skip_ws(hp + 15));

    hp = strstr(buf, "Authorization:");
    if (hp) {
        hp = skip_ws(hp + 14);
        if (str_ncmp_ci(hp, "Bearer ", 7) == 0) hp += 7;
        strncpy(req->auth, hp, sizeof req->auth - 1);
        p = strchr(req->auth, '\r');
        if (p) *p = 0;
    }
    buf[header_end] = saved;

    if (content_length > 0) {
        size_t body_len = (size_t)content_length;
        size_t have = used - (size_t)header_end;
        char *dst = req->body;
        if (body_len > sizeof req->body - 1) body_len = sizeof req->body - 1;
        if (have > body_len) have = body_len;
        memcpy(dst, buf + header_end, have);
        dst += have;
        body_len -= have;
        while (body_len > 0) {
            int n = recv(s, dst, (int)body_len, 0);
            if (n <= 0) break;
            dst += n;
            body_len -= (size_t)n;
        }
        *dst = 0;
    }
    return 1;
}

static const char *query_value(const Request *req, const char *key) {
    static char val[128];
    char needle[128];
    const char *p;
    char *amp;
    if (!req->query[0]) return NULL;
    snprintf(needle, sizeof needle, "%s=", key);
    p = strstr(req->query, needle);
    if (!p) return NULL;
    p += strlen(needle);
    strncpy(val, p, sizeof val - 1);
    amp = strchr(val, '&');
    if (amp) *amp = 0;
    return val;
}

/* ------------------------------ 路由处理 ------------------------------ */

static void output_products(char *out, size_t cap) {
    size_t n = 0;
    int i;
    n += (size_t)snprintf(out + n, cap - n, "{\"products\":[");
    for (i = 0; i < PRODUCT_COUNT; i++) {
        const Product *p = &PRODUCTS[i];
        char name[256], desc[256], image[256], badge[128], btype[64], cat[64];
        json_escape(p->name, name, sizeof name);
        json_escape(p->desc, desc, sizeof desc);
        json_escape(p->image, image, sizeof image);
        json_escape(p->badge, badge, sizeof badge);
        json_escape(p->badge_type, btype, sizeof btype);
        json_escape(p->category, cat, sizeof cat);
        n += (size_t)snprintf(out + n, cap - n,
            "%s{\"id\":\"%s\",\"name\":\"%s\",\"desc\":\"%s\",\"image\":\"%s\","
            "\"category\":\"%s\",\"badge\":\"%s\",\"badgeType\":\"%s\","
            "\"price\":%d,\"oldPrice\":%d,\"sales\":%d}",
            i ? "," : "", p->id, name, desc, image, cat, badge, btype,
            p->price, p->old_price, p->sales);
    }
    snprintf(out + n, cap - n, "]}");
}

static void output_user(const User *u, char *out, size_t cap) {
    char name[256], phone[64], acc[128];
    json_escape(u->name, name, sizeof name);
    json_escape(u->phone, phone, sizeof phone);
    json_escape(u->account, acc, sizeof acc);
    snprintf(out, cap, "{\"account\":\"%s\",\"name\":\"%s\",\"phone\":\"%s\"}", acc, name, phone);
}

static void output_auth_ok(sock_t s, const User *u) {
    char token[TOKEN_LEN];
    char user_json[512];
    char out[1024];
    new_token(u->account, token, sizeof token);
    output_user(u, user_json, sizeof user_json);
    snprintf(out, sizeof out, "{\"token\":\"%s\",\"user\":%s}", token, user_json);
    respond_json(s, 200, "OK", out);
}

static void output_cart(sock_t s, const Cart *c) {
    char out[4096];
    size_t n = 0;
    int count = 0, total = 0;
    const char *p;
    n += (size_t)snprintf(out + n, sizeof out - n, "{\"items\":[");
    p = c ? c->items : "";
    while (*p) {
        char pid[32] = {0};
        int qty = 0;
        const char *comma = strchr(p, ',');
        char seg[64];
        size_t seg_len = comma ? (size_t)(comma - p) : strlen(p);
        if (seg_len >= sizeof seg) seg_len = sizeof seg - 1;
        memcpy(seg, p, seg_len); seg[seg_len] = 0;
        if (sscanf(seg, "%31[^:]:%d", pid, &qty) == 2) {
            const Product *prod = find_product(pid);
            if (prod && qty > 0) {
                if (count > 0) n += (size_t)snprintf(out + n, sizeof out - n, ",");
                n += (size_t)snprintf(out + n, sizeof out - n,
                    "{\"id\":\"%s\",\"qty\":%d,\"name\":\"%s\",\"price\":%d,\"image\":\"%s\"}",
                    pid, qty, prod->name, prod->price, prod->image);
                total += prod->price * qty;
                count += qty;
            }
        }
        if (!comma) break;
        p = comma + 1;
    }
    snprintf(out + n, sizeof out - n, "],\"total\":%d,\"count\":%d}", total, count);
    respond_json(s, 200, "OK", out);
}

static void handle_client(sock_t s) {
    Request req;
    if (!read_request(s, &req)) {
        respond_json(s, 400, "Bad Request", "{\"error\":\"bad request\"}");
        return;
    }
    if (strcmp(req.method, "OPTIONS") == 0) {
        respond_json(s, 204, "No Content", "");
        return;
    }

    if (strcmp(req.path, "/api/health") == 0) {
        respond_json(s, 200, "OK", "{\"ok\":true,\"service\":\"geek-select-c-api\"}");
        return;
    }

    if (strcmp(req.path, "/api/products") == 0 && strcmp(req.method, "GET") == 0) {
        static char out[16384];
        output_products(out, sizeof out);
        respond_json(s, 200, "OK", out);
        return;
    }

    if (strcmp(req.path, "/api/auth/register") == 0 && strcmp(req.method, "POST") == 0) {
        char account[ACC_LEN] = {0}, password[128] = {0};
        User *u;
        if (!json_get_string(req.body, "account", account, sizeof account) ||
            !json_get_string(req.body, "password", password, sizeof password) ||
            strlen(account) < 2 || strlen(password) < 6) {
            respond_json(s, 400, "Bad Request", "{\"error\":\"account or password invalid\"}");
            return;
        }
        if (find_user(account)) {
            respond_json(s, 409, "Conflict", "{\"error\":\"account already exists\"}");
            return;
        }
        if (g_user_count >= MAX_USERS) {
            respond_json(s, 503, "Service Unavailable", "{\"error\":\"user limit reached\"}");
            return;
        }
        u = &g_users[g_user_count++];
        memset(u, 0, sizeof *u);
        strncpy(u->account, account, ACC_LEN - 1);
        hash_to_str(password, u->hash, sizeof u->hash);
        strncpy(u->name, account, NAME_LEN - 1);
        if (strlen(account) == 11 && strspn(account, "0123456789") == 11) {
            strncpy(u->phone, account, PHONE_LEN - 1);
        }
        save_users();
        output_auth_ok(s, u);
        return;
    }

    if (strcmp(req.path, "/api/auth/login") == 0 && strcmp(req.method, "POST") == 0) {
        char account[ACC_LEN] = {0}, password[128] = {0}, hash[HASH_LEN] = {0};
        User *u;
        if (!json_get_string(req.body, "account", account, sizeof account) ||
            !json_get_string(req.body, "password", password, sizeof password)) {
            respond_json(s, 400, "Bad Request", "{\"error\":\"missing account or password\"}");
            return;
        }
        u = find_user(account);
        hash_to_str(password, hash, sizeof hash);
        if (!u || strcmp(u->hash, hash) != 0) {
            respond_json(s, 401, "Unauthorized", "{\"error\":\"invalid account or password\"}");
            return;
        }
        output_auth_ok(s, u);
        return;
    }

    if (strcmp(req.path, "/api/auth/me") == 0 && strcmp(req.method, "GET") == 0) {
        Token *t = find_token(req.auth);
        if (!t) { respond_json(s, 401, "Unauthorized", "{\"error\":\"not logged in\"}"); return; }
        User *u = find_user(t->account);
        if (!u) { respond_json(s, 401, "Unauthorized", "{\"error\":\"not logged in\"}"); return; }
        char out[512];
        char user_json[384];
        output_user(u, user_json, sizeof user_json);
        snprintf(out, sizeof out, "{\"user\":%s}", user_json);
        respond_json(s, 200, "OK", out);
        return;
    }

    if (strcmp(req.path, "/api/cart") == 0) {
        Token *t = find_token(req.auth);
        Cart *c;
        if (!t) { respond_json(s, 401, "Unauthorized", "{\"error\":\"not logged in\"}"); return; }
        c = get_cart(t->account, 0);
        if (strcmp(req.method, "GET") == 0) {
            output_cart(s, c);
            return;
        }
        if (strcmp(req.method, "POST") == 0) {
            char id[32] = {0};
            int delta = 0;
            if (!json_get_string(req.body, "id", id, sizeof id) || !json_get_int(req.body, "delta", &delta) || !find_product(id)) {
                respond_json(s, 400, "Bad Request", "{\"error\":\"invalid item\"}");
                return;
            }
            if (!c) c = get_cart(t->account, 1);
            if (c) cart_change(c, id, delta);
            output_cart(s, c);
            return;
        }
        if (strcmp(req.method, "DELETE") == 0) {
            const char *id = query_value(&req, "id");
            if (!id || !find_product(id)) {
                respond_json(s, 400, "Bad Request", "{\"error\":\"invalid item\"}");
                return;
            }
            if (c) cart_change(c, id, 0);
            output_cart(s, c);
            return;
        }
    }

    if (strcmp(req.path, "/api/checkout") == 0 && strcmp(req.method, "POST") == 0) {
        if (!find_token(req.auth)) { respond_json(s, 401, "Unauthorized", "{\"error\":\"not logged in\"}"); return; }
        respond_json(s, 200, "OK", "{\"ok\":true,\"message\":\"demo site: no real payment\"}");
        return;
    }

    respond_json(s, 404, "Not Found", "{\"error\":\"not found\"}");
}

/* ------------------------------ main ------------------------------ */

int main(int argc, char **argv) {
    const char *host = "172.31.18.8";
    int port = 8080;
    int i;
    sock_t listen_fd, client_fd;
    struct sockaddr_in addr;
#ifdef _WIN32
    WSADATA wsa;
    if (WSAStartup(MAKEWORD(2, 2), &wsa) != 0) return 1;
#else
    signal(SIGPIPE, SIG_IGN);
#endif

    for (i = 1; i < argc; i++) {
        if (strcmp(argv[i], "--host") == 0 && i + 1 < argc) host = argv[++i];
        else if (strcmp(argv[i], "--port") == 0 && i + 1 < argc) port = atoi(argv[++i]);
    }

    srand((unsigned)time(NULL));
    load_users();
    load_carts();

    listen_fd = socket(AF_INET, SOCK_STREAM, 0);
#ifdef _WIN32
    if (listen_fd == INVALID_SOCKET) return 2;
#else
    if (listen_fd < 0) return 2;
#endif
    {
        int yes = 1;
        setsockopt(listen_fd, SOL_SOCKET, SO_REUSEADDR, (const char *)&yes, sizeof yes);
    }
    memset(&addr, 0, sizeof addr);
    addr.sin_family = AF_INET;
    addr.sin_port = htons((unsigned short)port);
    addr.sin_addr.s_addr = inet_addr(host);
    if (bind(listen_fd, (struct sockaddr *)&addr, sizeof addr) != 0) {
        fprintf(stderr, "bind failed on %s:%d\n", host, port);
        return 3;
    }
    if (listen(listen_fd, 16) != 0) return 4;

    printf("Geek Select C API listening on http://%s:%d\n", host, port);
    printf("Allowed frontend origin: https://dlp-sys.github.io/e_commerce_website-src/\n");
    fflush(stdout);

    while (1) {
        client_fd = accept(listen_fd, NULL, NULL);
#ifdef _WIN32
        if (client_fd == INVALID_SOCKET) continue;
#else
        if (client_fd < 0) continue;
#endif
        handle_client(client_fd);
        CLOSE_SOCK(client_fd);
    }
    CLOSE_SOCK(listen_fd);
#ifdef _WIN32
    WSACleanup();
#endif
    return 0;
}
