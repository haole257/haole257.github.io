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
 *   GET    /api/product?id=p1
 *   POST   /api/auth/register   {"account":"...","password":"..."}
 *   POST   /api/auth/login      {"account":"...","password":"..."}
 *   POST   /api/auth/logout     Authorization: Bearer <token>
 *   GET    /api/auth/me         Authorization: Bearer <token>
 *   GET    /api/cart            Authorization: Bearer <token>
 *   POST   /api/cart            {"id":"p1","delta":1}   Authorization: Bearer <token>
 *   DELETE /api/cart?id=p1      Authorization: Bearer <token>
 *   GET    /api/addresses       Authorization: Bearer <token>
 *   POST   /api/addresses       {"id?":"a1","name":"...","phone":"...","region":"...","detail":"...","isDefault":1}
 *   DELETE /api/addresses?id=a1 Authorization: Bearer <token>
 *   POST   /api/addresses/default {"id":"a1"}   Authorization: Bearer <token>
 *   POST   /api/checkout        {"addressId":"a1","payMethod":"alipay|balance"}
 *   GET    /api/orders          Authorization: Bearer <token>
 *   POST   /api/pay/qrcode      {"id":"GS..."}  生成/刷新支付宝沙箱支付二维码
 *   GET    /api/pay/status?id=GS...             查询支付宝支付状态（轮询）
 *   POST   /api/wallet/recharge/qrcode {"amountCents":10000} 生成支付宝扫码充值二维码
 *   GET    /api/wallet/recharge/status?id=RC...  查询充值是否到账（轮询，到账后自动加余额）
 *   POST   /api/wallet/withdraw {"amountCents":10000} 从演示余额提现
 *   POST   /api/orders/action   {"id":"GS...","action":"receive|cancel"}   (发货仅限商家后台操作；余额支付订单 receive 时从账户余额扣除订单金额；支付宝已支付订单不重复扣余额)
 *
 * 商家后台 API（需管理员 token）:
 *   POST   /api/admin/login      {"account":"admin","password":"admin123"}
 *   POST   /api/admin/logout
 *   GET    /api/admin/me
 *   POST   /api/admin/password   {"oldPassword":"...","newPassword":"..."}
 *   GET    /api/admin/overview?days=7
 *   GET    /api/admin/orders
 *   POST   /api/admin/order/action {"id":"GS...","action":"ship|receive|cancel"}
 *   GET    /api/admin/products
 *   POST   /api/admin/product/update {"id":"p1","price":3299,"oldPrice":3699,"stock":128}
 *   GET    /api/admin/users
 *   POST   /api/admin/user/update {"account":"demo","name":"...","phone":"...","idNo":"..."}
 *   POST   /api/admin/user/balance {"account":"demo","deltaCents":10000}
 *   GET    /api/admin/recharges
 *
 * 管理员账号保存在 data/admin.txt（默认 admin / admin123，可在后台修改密码）
 *
 * 支付宝沙箱配置（不入库）:
 *   将应用私钥 PEM 放到 data/alipay_private.pem（可用环境变量 ALIPAY_PRIVATE_KEY_FILE 覆盖）
 *   APPID 默认 9021000175614375，可用环境变量 ALIPAY_APP_ID 覆盖
 *
 * 数据文件: data/users.txt, data/tokens.txt, data/carts.txt, data/addresses.txt, data/orders.txt, data/recharges.txt
 * 前端部署地址: https://haole257.github.io/e_commerce_website-src/
 */

#ifdef _WIN32
  #include <winsock2.h>
  #include <ws2tcpip.h>
  #include <windows.h>
  #include <winhttp.h>
  #include <direct.h>
  #pragma comment(lib, "ws2_32.lib")
  #pragma comment(lib, "winhttp.lib")
  #define CLOSE_SOCK(s) closesocket(s)
  #define str_cmp_ci _stricmp
  #define str_ncmp_ci _strnicmp
  typedef SOCKET sock_t;
  #include <openssl/evp.h>
  #include <openssl/pem.h>
  #include <openssl/bio.h>
  #include <openssl/err.h>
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
#include <limits.h>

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
    int stock;
} Product;

static Product PRODUCTS[] = {
    {"p1","星曜 X7 Pro 智能手机","2K 高刷屏 · 旗舰三摄 · 5000mAh 大电池","assets/product-phone.png","phone","热卖","hot",3299,3699,2841,128},
    {"p2","静界 ANC 头戴式降噪耳机","主动降噪 · 40 小时续航 · 空间音频","assets/product-headphones.png","audio","直降 200","",899,1099,5320,86},
    {"p3","轻翼 Air 14 超薄笔记本","1.2kg 轻薄机身 · 2.8K 屏 · 全天续航","assets/product-laptop.png","computer","新品","new",5699,6299,1260,42},
    {"p4","脉动 S2 智能运动手表","血氧心率监测 · 100+ 运动模式 · 防水","assets/product-watch.png","wearable","热卖","hot",799,999,3672,210},
    {"p5","机械师 K87 无线机械键盘","客制化轴体 · 三模连接 · RGB 背光","assets/product-keyboard.png","accessory","限时价","",429,559,4180,156},
    {"p6","光影 M1 微单相机","2400 万像素 · 4K 视频 · 五轴防抖","assets/product-camera.png","camera","新品","new",4299,4699,856,23},
    {"p7","星曜 X7 标准版 智能手机","6.7 英寸护眼屏 · 大电池 · 影像增强","assets/product-phone.png","phone","直降 300","",2699,2999,1905,64},
    {"p8","静界 Lite 真无线蓝牙耳机","轻盈入耳 · 低延迟 · 通话降噪","assets/product-headphones.png","audio","新人价","",399,499,6210,320}
};
#define PRODUCT_COUNT ((int)(sizeof(PRODUCTS) / sizeof(PRODUCTS[0])))

static Product *find_product(const char *id) {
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
#define UID_LEN 24
#define IDNO_LEN 24

#define MAX_ADDRS  256
#define MAX_ORDERS 512
#define MAX_RECHARGES 256
#define ADDR_ID_LEN 24
#define RECHARGE_ID_LEN 32
#define REGION_LEN 128
#define DETAIL_LEN 192
#define ORDER_ID_LEN 32
#define ORDER_TIME_LEN 32
#define ORDER_STATUS_LEN 16
#define ORDER_PAY_LEN 16
#define TRADE_NO_LEN 64

typedef struct { char account[ACC_LEN]; char hash[HASH_LEN]; char name[NAME_LEN]; char phone[PHONE_LEN]; char uid[UID_LEN]; long long balance; char id_no[IDNO_LEN]; } User;
typedef struct { char account[ACC_LEN]; char items[ITEMS_LEN]; } Cart;
typedef struct { char token[TOKEN_LEN]; char account[ACC_LEN]; time_t exp; int is_admin; } Token;
typedef struct {
    char id[ADDR_ID_LEN];
    char account[ACC_LEN];
    char name[NAME_LEN];
    char phone[PHONE_LEN];
    char region[REGION_LEN];
    char detail[DETAIL_LEN];
    int  is_default;
} Address;
typedef struct {
    char id[ORDER_ID_LEN];
    char account[ACC_LEN];
    char items[ITEMS_LEN];
    int  total;
    char status[ORDER_STATUS_LEN];
    char created[ORDER_TIME_LEN];
    char addr_name[NAME_LEN];
    char addr_phone[PHONE_LEN];
    char addr_region[REGION_LEN];
    char addr_detail[DETAIL_LEN];
    char pay_method[ORDER_PAY_LEN];   /* "balance" 或 "alipay" */
    int  paid;                        /* 支付宝扫码是否已支付 */
    char trade_no[TRADE_NO_LEN];
} Order;
typedef struct {
    char id[RECHARGE_ID_LEN];
    char account[ACC_LEN];
    int  amount_cents;
    int  paid;
    char created[ORDER_TIME_LEN];
    char trade_no[TRADE_NO_LEN];
} Recharge;

static User  g_users[MAX_USERS];
static int   g_user_count = 0;
static Cart  g_carts[MAX_CARTS];
static int   g_cart_count = 0;
static Token g_tokens[MAX_TOKENS];
static int   g_token_count = 0;
static Address g_addrs[MAX_ADDRS];
static int   g_addr_count = 0;
static Order g_orders[MAX_ORDERS];
static int   g_order_count = 0;
static Recharge g_recharges[MAX_RECHARGES];
static int   g_recharge_count = 0;

static char g_admin_account[ACC_LEN] = "admin";
static char g_admin_hash[HASH_LEN] = "";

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

static void save_tokens(void);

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

static void new_token_ex(const char *account, int is_admin, char *out, size_t cap) {
    snprintf(out, cap, "%08x%08x", (unsigned)time(NULL), (unsigned)rand());
    if (g_token_count >= MAX_TOKENS) {
        memmove(g_tokens, g_tokens + 1, (size_t)(MAX_TOKENS - 1) * sizeof(Token));
        g_token_count = MAX_TOKENS - 1;
    }
    memset(&g_tokens[g_token_count], 0, sizeof(Token));
    strncpy(g_tokens[g_token_count].token, out, TOKEN_LEN - 1);
    strncpy(g_tokens[g_token_count].account, account, ACC_LEN - 1);
    g_tokens[g_token_count].token[TOKEN_LEN - 1] = 0;
    g_tokens[g_token_count].account[ACC_LEN - 1] = 0;
    g_tokens[g_token_count].exp = time(NULL) + 7 * 24 * 3600;
    g_tokens[g_token_count].is_admin = is_admin ? 1 : 0;
    g_token_count++;
    save_tokens();
}

static void new_token(const char *account, char *out, size_t cap) {
    new_token_ex(account, 0, out, cap);
}

/* ------------------------------ 数据持久化 ------------------------------ */

static void ensure_data_dir(void) {
#ifdef _WIN32
    _mkdir("data");
#else
    mkdir("data", 0755);
#endif
}

static unsigned g_uid_seq = 0;

static void gen_uid(char *out, size_t cap) {
    snprintf(out, cap, "2088%06u%05u", (unsigned)(time(NULL) % 1000000), (unsigned)((rand() + (int)g_uid_seq++) % 100000));
}

static void save_users(void) {
    FILE *f = fopen("data/users.txt", "w");
    int i;
    if (!f) return;
    for (i = 0; i < g_user_count; i++) {
        fprintf(f, "%s|%s|%s|%s|%s|%lld|%s\n", g_users[i].account, g_users[i].hash, g_users[i].name,
                g_users[i].phone, g_users[i].uid, g_users[i].balance, g_users[i].id_no);
    }
    fclose(f);
}

static void load_users(void) {
    FILE *f;
    char line[1024];
    ensure_data_dir();
    f = fopen("data/users.txt", "r");
    if (f) {
        while (fgets(line, sizeof line, f) && g_user_count < MAX_USERS) {
            char *parts[7] = {0};
            int nparts = 0;
            char *nl, *cur;
            User *u = &g_users[g_user_count];
            nl = strchr(line, '\n'); if (nl) *nl = 0;
            nl = strchr(line, '\r'); if (nl) *nl = 0;
            cur = line;
            parts[nparts++] = cur;
            while (nparts < 7) {
                char *sep = strchr(cur, '|');
                if (!sep) break;
                *sep = 0;
                cur = sep + 1;
                parts[nparts++] = cur;
            }
            if (nparts < 4) continue;
            memset(u, 0, sizeof *u);
            strncpy(u->account, parts[0], ACC_LEN - 1);
            strncpy(u->hash, parts[1], HASH_LEN - 1);
            strncpy(u->name, parts[2], NAME_LEN - 1);
            strncpy(u->phone, parts[3], PHONE_LEN - 1);
            if (nparts >= 5) strncpy(u->uid, parts[4], UID_LEN - 1);
            if (nparts >= 6) u->balance = atoll(parts[5]);
            if (nparts >= 7) strncpy(u->id_no, parts[6], IDNO_LEN - 1);
            if (!u->uid[0]) gen_uid(u->uid, sizeof u->uid);
            if (nparts < 6 && strcmp(u->account, "demo") == 0) u->balance = 888800;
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
        u->balance = 888800;
        gen_uid(u->uid, sizeof u->uid);
    }
    save_users();
}

static void save_admin(void) {
    FILE *f = fopen("data/admin.txt", "w");
    if (!f) return;
    fprintf(f, "%s|%s\n", g_admin_account, g_admin_hash);
    fclose(f);
}

static void load_admin(void) {
    FILE *f;
    char line[256];
    ensure_data_dir();
    f = fopen("data/admin.txt", "r");
    if (f) {
        if (fgets(line, sizeof line, f)) {
            char acc[ACC_LEN] = {0}, hash[HASH_LEN] = {0};
            if (sscanf(line, "%63[^|]|%15s", acc, hash) == 2 && acc[0] && hash[0]) {
                strncpy(g_admin_account, acc, ACC_LEN - 1);
                strncpy(g_admin_hash, hash, HASH_LEN - 1);
            }
        }
        fclose(f);
    }
    if (!g_admin_hash[0]) {
        strcpy(g_admin_account, "admin");
        hash_to_str("admin123", g_admin_hash, sizeof g_admin_hash);
        save_admin();
    }
}

static void save_products(void) {
    FILE *f = fopen("data/products.txt", "w");
    int i;
    if (!f) return;
    for (i = 0; i < PRODUCT_COUNT; i++) {
        fprintf(f, "%s|%d|%d|%d\n", PRODUCTS[i].id, PRODUCTS[i].price, PRODUCTS[i].old_price, PRODUCTS[i].stock);
    }
    fclose(f);
}

static void load_products(void) {
    FILE *f = fopen("data/products.txt", "r");
    char line[256];
    if (!f) return;
    while (fgets(line, sizeof line, f)) {
        char id[32] = {0};
        int price = 0, old_price = 0, stock = 0;
        Product *p;
        if (sscanf(line, "%31[^|]|%d|%d|%d", id, &price, &old_price, &stock) != 4) continue;
        p = find_product(id);
        if (!p) continue;
        if (price >= 1) p->price = price;
        if (old_price >= 0) p->old_price = old_price;
        if (stock >= 0) p->stock = stock;
    }
    fclose(f);
}

/* 下单扣库存 / 取消订单恢复库存；direction = -1 扣减，+1 恢复 */
static int stock_adjust_items(const char *items, int direction) {
    const char *p = items;
    if (!items || !*items || direction == 0) return 1;
    if (direction < 0) {
        p = items;
        while (*p) {
            char pid[32] = {0}, seg[64];
            int q = 0;
            const char *comma = strchr(p, ',');
            size_t seg_len = comma ? (size_t)(comma - p) : strlen(p);
            const Product *prod;
            if (seg_len >= sizeof seg) seg_len = sizeof seg - 1;
            memcpy(seg, p, seg_len); seg[seg_len] = 0;
            if (sscanf(seg, "%31[^:]:%d", pid, &q) == 2) {
                prod = find_product(pid);
                if (!prod || q <= 0 || prod->stock < q) return 0;
            }
            if (!comma) break;
            p = comma + 1;
        }
    }
    p = items;
    while (*p) {
        char pid[32] = {0}, seg[64];
        int q = 0;
        const char *comma = strchr(p, ',');
        size_t seg_len = comma ? (size_t)(comma - p) : strlen(p);
        Product *prod;
        if (seg_len >= sizeof seg) seg_len = sizeof seg - 1;
        memcpy(seg, p, seg_len); seg[seg_len] = 0;
        if (sscanf(seg, "%31[^:]:%d", pid, &q) == 2) {
            prod = find_product(pid);
            if (prod && q > 0) {
                if (direction < 0) prod->stock -= q;
                else if (direction > 0) {
                    prod->stock += q;
                    if (prod->stock > 10000000) prod->stock = 10000000;
                }
            }
        }
        if (!comma) break;
        p = comma + 1;
    }
    save_products();
    return 1;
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

static void save_tokens(void) {
    FILE *f = fopen("data/tokens.txt", "w");
    int i;
    if (!f) return;
    for (i = 0; i < g_token_count; i++) {
        fprintf(f, "%s|%s|%ld|%d\n", g_tokens[i].token, g_tokens[i].account, (long)g_tokens[i].exp, g_tokens[i].is_admin);
    }
    fclose(f);
}

static void load_tokens(void) {
    FILE *f = fopen("data/tokens.txt", "r");
    char line[512];
    long now = (long)time(NULL);
    if (!f) return;
    while (fgets(line, sizeof line, f) && g_token_count < MAX_TOKENS) {
        char *p1, *p2, *p3, *nl;
        long exp;
        nl = strchr(line, '\n'); if (nl) *nl = 0;
        nl = strchr(line, '\r'); if (nl) *nl = 0;
        p1 = strchr(line, '|'); if (!p1) continue;
        *p1++ = 0;
        p2 = strchr(p1, '|'); if (!p2) continue;
        *p2++ = 0;
        p3 = strchr(p2, '|');
        if (p3) *p3++ = 0;
        exp = atol(p2);
        if (exp < now) continue;
        memset(&g_tokens[g_token_count], 0, sizeof(Token));
        strncpy(g_tokens[g_token_count].token, line, TOKEN_LEN - 1);
        strncpy(g_tokens[g_token_count].account, p1, ACC_LEN - 1);
        g_tokens[g_token_count].exp = (time_t)exp;
        g_tokens[g_token_count].is_admin = p3 ? atoi(p3) : 0;
        g_token_count++;
    }
    fclose(f);
}

static void revoke_token(const char *token) {
    int i, j;
    if (!token || !*token) return;
    for (i = 0; i < g_token_count; i++) {
        if (strcmp(g_tokens[i].token, token) == 0) {
            for (j = i; j + 1 < g_token_count; j++) g_tokens[j] = g_tokens[j + 1];
            g_token_count--;
            save_tokens();
            return;
        }
    }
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
                qty = (delta == 0) ? 0 : (qty + delta);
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

/* ------------------------------ 地址与订单存储 ------------------------------ */

static void clean_field(char *s) {
    for (; *s; s++) {
        if (*s == '|' || *s == '\n' || *s == '\r') *s = ' ';
    }
}

static int split_pipe(char *line, char **parts, int max_parts) {
    int n = 0;
    char *p = line;
    char *sep = strchr(p, '\n');
    if (sep) *sep = 0;
    sep = strchr(p, '\r');
    if (sep) *sep = 0;
    if (max_parts <= 0) return 0;
    parts[n++] = p;
    while (n < max_parts) {
        sep = strchr(p, '|');
        if (!sep) break;
        *sep = 0;
        p = sep + 1;
        parts[n++] = p;
    }
    return n;
}

static void save_addresses(void) {
    FILE *f = fopen("data/addresses.txt", "w");
    int i;
    if (!f) return;
    for (i = 0; i < g_addr_count; i++) {
        fprintf(f, "%s|%s|%s|%s|%s|%s|%d\n",
            g_addrs[i].account, g_addrs[i].id, g_addrs[i].name, g_addrs[i].phone,
            g_addrs[i].region, g_addrs[i].detail, g_addrs[i].is_default);
    }
    fclose(f);
}

static void load_addresses(void) {
    FILE *f = fopen("data/addresses.txt", "r");
    char line[1024];
    if (!f) return;
    while (fgets(line, sizeof line, f) && g_addr_count < MAX_ADDRS) {
        char *parts[7];
        Address *a;
        if (split_pipe(line, parts, 7) < 7) continue;
        a = &g_addrs[g_addr_count];
        memset(a, 0, sizeof *a);
        strncpy(a->account, parts[0], ACC_LEN - 1);
        strncpy(a->id, parts[1], ADDR_ID_LEN - 1);
        strncpy(a->name, parts[2], NAME_LEN - 1);
        strncpy(a->phone, parts[3], PHONE_LEN - 1);
        strncpy(a->region, parts[4], REGION_LEN - 1);
        strncpy(a->detail, parts[5], DETAIL_LEN - 1);
        a->is_default = atoi(parts[6]);
        if (!a->id[0]) continue;
        g_addr_count++;
    }
    fclose(f);
}

static void save_orders(void) {
    FILE *f = fopen("data/orders.txt", "w");
    int i;
    if (!f) return;
    for (i = 0; i < g_order_count; i++) {
        fprintf(f, "%s|%s|%s|%d|%s|%s|%s|%s|%s|%s|%s|%d|%s\n",
            g_orders[i].account, g_orders[i].id, g_orders[i].items, g_orders[i].total,
            g_orders[i].status, g_orders[i].created, g_orders[i].addr_name,
            g_orders[i].addr_phone, g_orders[i].addr_region, g_orders[i].addr_detail,
            g_orders[i].pay_method[0] ? g_orders[i].pay_method : "balance",
            g_orders[i].paid, g_orders[i].trade_no);
    }
    fclose(f);
}

static void load_orders(void) {
    FILE *f = fopen("data/orders.txt", "r");
    char line[2048];
    if (!f) return;
    while (fgets(line, sizeof line, f) && g_order_count < MAX_ORDERS) {
        char *parts[13];
        int nparts;
        Order *o;
        nparts = split_pipe(line, parts, 13);
        if (nparts < 10) continue;
        o = &g_orders[g_order_count];
        memset(o, 0, sizeof *o);
        strncpy(o->account, parts[0], ACC_LEN - 1);
        strncpy(o->id, parts[1], ORDER_ID_LEN - 1);
        strncpy(o->items, parts[2], ITEMS_LEN - 1);
        o->total = atoi(parts[3]);
        strncpy(o->status, parts[4], ORDER_STATUS_LEN - 1);
        strncpy(o->created, parts[5], ORDER_TIME_LEN - 1);
        strncpy(o->addr_name, parts[6], NAME_LEN - 1);
        strncpy(o->addr_phone, parts[7], PHONE_LEN - 1);
        strncpy(o->addr_region, parts[8], REGION_LEN - 1);
        strncpy(o->addr_detail, parts[9], DETAIL_LEN - 1);
        if (nparts >= 11 && parts[10][0]) strncpy(o->pay_method, parts[10], ORDER_PAY_LEN - 1);
        else strcpy(o->pay_method, "balance");
        if (nparts >= 12) o->paid = atoi(parts[11]);
        if (nparts >= 13) strncpy(o->trade_no, parts[12], TRADE_NO_LEN - 1);
        if (!o->id[0] || !o->status[0]) continue;
        g_order_count++;
    }
    fclose(f);
}

static void save_recharges(void) {
    FILE *f = fopen("data/recharges.txt", "w");
    int i;
    if (!f) return;
    for (i = 0; i < g_recharge_count; i++) {
        fprintf(f, "%s|%s|%d|%d|%s|%s\n",
            g_recharges[i].id, g_recharges[i].account, g_recharges[i].amount_cents,
            g_recharges[i].paid, g_recharges[i].created, g_recharges[i].trade_no);
    }
    fclose(f);
}

static void load_recharges(void) {
    FILE *f = fopen("data/recharges.txt", "r");
    char line[1024];
    if (!f) return;
    while (fgets(line, sizeof line, f) && g_recharge_count < MAX_RECHARGES) {
        char *parts[6];
        Recharge *r;
        if (split_pipe(line, parts, 6) < 6) continue;
        r = &g_recharges[g_recharge_count];
        memset(r, 0, sizeof *r);
        strncpy(r->id, parts[0], RECHARGE_ID_LEN - 1);
        strncpy(r->account, parts[1], ACC_LEN - 1);
        r->amount_cents = atoi(parts[2]);
        r->paid = atoi(parts[3]);
        strncpy(r->created, parts[4], ORDER_TIME_LEN - 1);
        strncpy(r->trade_no, parts[5], TRADE_NO_LEN - 1);
        if (!r->id[0] || r->amount_cents <= 0) continue;
        g_recharge_count++;
    }
    fclose(f);
}

static void gen_order_id(char *out, size_t cap) {
    time_t now = time(NULL);
    struct tm *lt = localtime(&now);
    char ts[24], suffix[8];
    int guard = 0, dup = 0, k;
    strftime(ts, sizeof ts, "%y%m%d%H%M%S", lt);
    do {
        snprintf(suffix, sizeof suffix, "%02X", (unsigned)(rand() & 0xFF));
        snprintf(out, cap, "GS%s%s", ts, suffix);
        dup = 0;
        for (k = 0; k < g_order_count; k++) {
            if (strcmp(g_orders[k].id, out) == 0) { dup = 1; break; }
        }
    } while (dup && ++guard < 200);
}

static void gen_recharge_id(char *out, size_t cap) {
    time_t now = time(NULL);
    struct tm *lt = localtime(&now);
    char ts[24], suffix[8];
    int guard = 0, dup = 0, k;
    strftime(ts, sizeof ts, "%y%m%d%H%M%S", lt);
    do {
        snprintf(suffix, sizeof suffix, "%02X", (unsigned)(rand() & 0xFF));
        snprintf(out, cap, "RC%s%s", ts, suffix);
        dup = 0;
        for (k = 0; k < g_recharge_count; k++) {
            if (strcmp(g_recharges[k].id, out) == 0) { dup = 1; break; }
        }
    } while (dup && ++guard < 200);
}

static int count_addresses(const char *account) {
    int i, n = 0;
    for (i = 0; i < g_addr_count; i++) {
        if (strcmp(g_addrs[i].account, account) == 0) n++;
    }
    return n;
}

static Address *find_address(const char *account, const char *id) {
    int i;
    if (!id || !*id) return NULL;
    for (i = 0; i < g_addr_count; i++) {
        if (strcmp(g_addrs[i].account, account) == 0 && strcmp(g_addrs[i].id, id) == 0) {
            return &g_addrs[i];
        }
    }
    return NULL;
}

static void set_default_address(const char *account, const char *id) {
    int i;
    for (i = 0; i < g_addr_count; i++) {
        if (strcmp(g_addrs[i].account, account) == 0) {
            g_addrs[i].is_default = (strcmp(g_addrs[i].id, id) == 0) ? 1 : 0;
        }
    }
    save_addresses();
}

static void ensure_default_address(const char *account) {
    int i, has_default = 0, first = -1;
    for (i = 0; i < g_addr_count; i++) {
        if (strcmp(g_addrs[i].account, account) != 0) continue;
        if (first < 0) first = i;
        if (g_addrs[i].is_default) has_default = 1;
    }
    if (!has_default && first >= 0) set_default_address(account, g_addrs[first].id);
}

static void remove_address(Address *a) {
    int idx = (int)(a - g_addrs);
    if (idx < 0 || idx >= g_addr_count) return;
    memmove(&g_addrs[idx], &g_addrs[idx + 1], (size_t)(g_addr_count - idx - 1) * sizeof(Address));
    g_addr_count--;
    save_addresses();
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

/* ------------------------------ 支付宝沙箱扫码支付 ------------------------------ */

#define ALIPAY_APP_ID_DEFAULT "9021000175614375"
#define ALIPAY_PRIVATE_KEY_DEFAULT "data/alipay_private.pem"

#ifdef _WIN32

typedef struct {
    char key[32];
    char value[2048];
} AlipayParam;

static int alipay_param_cmp(const void *a, const void *b) {
    return strcmp(((const AlipayParam *)a)->key, ((const AlipayParam *)b)->key);
}

static void url_encode(const char *s, char *out, size_t cap) {
    static const char hex[] = "0123456789ABCDEF";
    size_t n = 0;
    for (; s && *s && n + 4 < cap; s++) {
        unsigned char c = (unsigned char)*s;
        if (isalnum(c) || c == '-' || c == '_' || c == '.' || c == '~') {
            out[n++] = (char)c;
        } else {
            out[n++] = '%';
            out[n++] = hex[c >> 4];
            out[n++] = hex[c & 15];
        }
    }
    out[n] = 0;
}

static int read_text_file(const char *path, char *buf, size_t cap) {
    FILE *f;
    size_t n;
    if (!path || !*path || !buf || cap == 0) return 0;
    f = fopen(path, "rb");
    if (!f) return 0;
    n = fread(buf, 1, cap - 1, f);
    fclose(f);
    buf[n] = 0;
    return n > 0;
}

static void alipay_beijing_time(char *out, size_t cap) {
    time_t t = time(NULL) + 8 * 3600;
    struct tm *g = gmtime(&t);
    if (g) strftime(out, cap, "%Y-%m-%d %H:%M:%S", g);
    else if (cap) out[0] = 0;
}

static int alipay_rsa2_sign(const char *content, const char *pem, char *out_b64, size_t cap) {
    BIO *bio = BIO_new_mem_buf((const void *)pem, -1);
    EVP_PKEY *pkey = NULL;
    EVP_MD_CTX *ctx = NULL;
    unsigned char sig[512];
    size_t sig_len = sizeof sig;
    int b64_len;
    int ok = 0;

    if (!bio) return 0;
    pkey = PEM_read_bio_PrivateKey(bio, NULL, NULL, NULL);
    BIO_free(bio);
    if (!pkey) return 0;

    ctx = EVP_MD_CTX_new();
    if (!ctx) { EVP_PKEY_free(pkey); return 0; }
    if (EVP_DigestSignInit(ctx, NULL, EVP_sha256(), NULL, pkey) == 1 &&
        EVP_DigestSignUpdate(ctx, content, strlen(content)) == 1 &&
        EVP_DigestSignFinal(ctx, sig, &sig_len) == 1 &&
        sig_len <= (size_t)INT_MAX) {
        if ((size_t)((sig_len + 2) / 3) * 4 + 1 <= cap) {
            b64_len = EVP_EncodeBlock((unsigned char *)out_b64, sig, (int)sig_len);
            if (b64_len > 0) {
                out_b64[b64_len] = 0;
                ok = 1;
            }
        }
    }
    EVP_MD_CTX_free(ctx);
    EVP_PKEY_free(pkey);
    return ok;
}

static int alipay_https_post(const char *body, char *resp, size_t cap, char *err, size_t err_cap) {
    static const wchar_t HOST[] = L"openapi-sandbox.dl.alipaydev.com";
    static const wchar_t PATH[] = L"/gateway.do";
    static const wchar_t HEADERS[] = L"Content-Type: application/x-www-form-urlencoded;charset=utf-8\r\n";
    HINTERNET ses = NULL, con = NULL, req = NULL;
    DWORD total = 0, avail = 0, got = 0;
    int ok = 0;

    if (cap == 0) return 0;
    resp[0] = 0;
    ses = WinHttpOpen(L"GeekSelectAlipay/1.0",
                      WINHTTP_ACCESS_TYPE_NO_PROXY,
                      WINHTTP_NO_PROXY_NAME, WINHTTP_NO_PROXY_BYPASS, 0);
    if (!ses) { snprintf(err, err_cap, "初始化网络组件失败（%lu）", (unsigned long)GetLastError()); return 0; }
    WinHttpSetTimeouts(ses, 5000, 5000, 8000, 8000);
    con = WinHttpConnect(ses, HOST, INTERNET_DEFAULT_HTTPS_PORT, 0);
    if (!con) { snprintf(err, err_cap, "连接支付宝网关失败（%lu）", (unsigned long)GetLastError()); goto done; }
    req = WinHttpOpenRequest(con, L"POST", PATH, NULL, WINHTTP_NO_REFERER,
                             WINHTTP_DEFAULT_ACCEPT_TYPES, WINHTTP_FLAG_SECURE);
    if (!req) { snprintf(err, err_cap, "创建请求失败（%lu）", (unsigned long)GetLastError()); goto done; }
    if (!WinHttpSendRequest(req, HEADERS, (DWORD)-1L, (LPVOID)body, (DWORD)strlen(body),
                            (DWORD)strlen(body), 0) ||
        !WinHttpReceiveResponse(req, NULL)) {
        snprintf(err, err_cap, "请求支付宝网关失败（%lu）", (unsigned long)GetLastError());
        goto done;
    }
    while (WinHttpQueryDataAvailable(req, &avail) && avail > 0) {
        DWORD want = avail;
        if ((size_t)total + want >= cap - 1) want = (DWORD)(cap - 1 - total);
        if (want == 0) break;
        if (!WinHttpReadData(req, resp + total, want, &got) || got == 0) break;
        total += got;
        resp[total] = 0;
    }
    if (total > 0) ok = 1;
    else snprintf(err, err_cap, "支付宝网关返回了空响应");

done:
    if (req) WinHttpCloseHandle(req);
    if (con) WinHttpCloseHandle(con);
    if (ses) WinHttpCloseHandle(ses);
    return ok;
}

static int alipay_call_api(const char *method, const char *biz, char *resp, size_t cap,
                           char *err, size_t err_cap) {
    const char *key_path = getenv("ALIPAY_PRIVATE_KEY_FILE");
    const char *app_id = getenv("ALIPAY_APP_ID");
    char pem[8192];
    AlipayParam params[12];
    int n = 0, i;
    char ts[32];
    char content[8192];
    char sign_b64[1024];
    char body[16384];
    size_t cn = 0, bn = 0;
    char tmp[4096];

    if (!key_path || !*key_path) key_path = ALIPAY_PRIVATE_KEY_DEFAULT;
    if (!app_id || !*app_id) app_id = ALIPAY_APP_ID_DEFAULT;
    if (!read_text_file(key_path, pem, sizeof pem)) {
        snprintf(err, err_cap, "支付宝未配置：缺少应用私钥文件 %s", key_path);
        return 0;
    }
    alipay_beijing_time(ts, sizeof ts);

    snprintf(params[n].key, sizeof params[n].key, "%s", "app_id");
    snprintf(params[n].value, sizeof params[n].value, "%s", app_id); n++;
    snprintf(params[n].key, sizeof params[n].key, "%s", "biz_content");
    snprintf(params[n].value, sizeof params[n].value, "%s", biz); n++;
    snprintf(params[n].key, sizeof params[n].key, "%s", "charset");
    snprintf(params[n].value, sizeof params[n].value, "%s", "utf-8"); n++;
    snprintf(params[n].key, sizeof params[n].key, "%s", "format");
    snprintf(params[n].value, sizeof params[n].value, "%s", "JSON"); n++;
    snprintf(params[n].key, sizeof params[n].key, "%s", "method");
    snprintf(params[n].value, sizeof params[n].value, "%s", method); n++;
    snprintf(params[n].key, sizeof params[n].key, "%s", "sign_type");
    snprintf(params[n].value, sizeof params[n].value, "%s", "RSA2"); n++;
    snprintf(params[n].key, sizeof params[n].key, "%s", "timestamp");
    snprintf(params[n].value, sizeof params[n].value, "%s", ts); n++;
    snprintf(params[n].key, sizeof params[n].key, "%s", "version");
    snprintf(params[n].value, sizeof params[n].value, "%s", "1.0"); n++;

    qsort(params, (size_t)n, sizeof params[0], alipay_param_cmp);
    content[0] = 0;
    for (i = 0; i < n; i++) {
        cn += (size_t)snprintf(content + cn, sizeof content - cn, "%s%s=%s",
                               i ? "&" : "", params[i].key, params[i].value);
    }
    if (!alipay_rsa2_sign(content, pem, sign_b64, sizeof sign_b64)) {
        snprintf(err, err_cap, "支付宝应用私钥无效，无法完成 RSA2 签名");
        return 0;
    }
    body[0] = 0;
    for (i = 0; i < n; i++) {
        url_encode(params[i].value, tmp, sizeof tmp);
        bn += (size_t)snprintf(body + bn, sizeof body - bn, "%s%s=%s",
                               i ? "&" : "", params[i].key, tmp);
    }
    url_encode(sign_b64, tmp, sizeof tmp);
    snprintf(body + bn, sizeof body - bn, "&sign=%s", tmp);
    return alipay_https_post(body, resp, cap, err, err_cap);
}

static int alipay_error_retryable(const char *err) {
    if (!err) return 0;
    return strstr(err, "ACQ.SYSTEM_ERROR") != NULL ||
           strstr(err, "isp.unknow-error") != NULL ||
           strstr(err, "请求支付宝网关失败") != NULL ||
           strstr(err, "连接支付宝网关失败") != NULL ||
           strstr(err, "返回了空响应") != NULL ||
           strstr(err, "无法解析") != NULL;
}

static int alipay_precreate(const char *order_id, int total_cents, const char *title,
                            char *qr, size_t qr_cap, char *err, size_t err_cap) {
    char subject_raw[160], subject[512], biz[1024], resp[16384];
    char code[32] = {0}, sub_code[128] = {0}, sub_msg[512] = {0};
    int yuan = total_cents / 100, cent = total_cents % 100;

    snprintf(subject_raw, sizeof subject_raw, "%s %s", title && title[0] ? title : "极客选品订单", order_id);
    json_escape(subject_raw, subject, sizeof subject);
    snprintf(biz, sizeof biz,
        "{\"out_trade_no\":\"%s\",\"total_amount\":\"%d.%02d\",\"subject\":\"%s\"}",
        order_id, yuan, cent, subject);
    if (!alipay_call_api("alipay.trade.precreate", biz, resp, sizeof resp, err, err_cap)) return 0;
    if (!json_get_string(resp, "code", code, sizeof code)) {
        snprintf(err, err_cap, "支付宝返回内容无法解析");
        return 0;
    }
    if (strcmp(code, "10000") != 0) {
        json_get_string(resp, "sub_code", sub_code, sizeof sub_code);
        json_get_string(resp, "sub_msg", sub_msg, sizeof sub_msg);
        if (strcmp(sub_code, "isv.invalid-signature") == 0) {
            snprintf(err, err_cap, "支付宝验签失败：请确认沙箱应用已切换为「自定义密钥」并填入本机对应的应用公钥");
        } else {
            snprintf(err, err_cap, "支付宝下单失败：%s %s", sub_code[0] ? sub_code : code, sub_msg);
        }
        return 0;
    }
    if (!json_get_string(resp, "qr_code", qr, qr_cap) || !qr[0]) {
        snprintf(err, err_cap, "支付宝未返回支付二维码");
        return 0;
    }
    return 1;
}

static int alipay_query_paid(const char *order_id, int *paid, char *trade_no, size_t trade_no_cap,
                             char *err, size_t err_cap) {
    char biz[256], resp[16384];
    char code[32] = {0}, sub_code[128] = {0}, sub_msg[512] = {0};
    char status[64] = {0};

    *paid = 0;
    if (trade_no && trade_no_cap) trade_no[0] = 0;
    snprintf(biz, sizeof biz, "{\"out_trade_no\":\"%s\"}", order_id);
    if (!alipay_call_api("alipay.trade.query", biz, resp, sizeof resp, err, err_cap)) return 0;
    if (!json_get_string(resp, "code", code, sizeof code)) {
        snprintf(err, err_cap, "支付宝查询结果无法解析");
        return 0;
    }
    if (strcmp(code, "10000") != 0) {
        json_get_string(resp, "sub_code", sub_code, sizeof sub_code);
        if (strcmp(sub_code, "ACQ.TRADE_NOT_EXIST") == 0) return 1;
        json_get_string(resp, "sub_msg", sub_msg, sizeof sub_msg);
        if (strcmp(sub_code, "isv.invalid-signature") == 0) {
            snprintf(err, err_cap, "支付宝验签失败：请确认沙箱应用已切换为「自定义密钥」并填入本机对应的应用公钥");
        } else {
            snprintf(err, err_cap, "支付宝查单失败：%s %s", sub_code[0] ? sub_code : code, sub_msg);
        }
        return 0;
    }
    json_get_string(resp, "trade_status", status, sizeof status);
    if (strcmp(status, "TRADE_SUCCESS") == 0 || strcmp(status, "TRADE_FINISHED") == 0) {
        *paid = 1;
        if (trade_no && trade_no_cap) json_get_string(resp, "trade_no", trade_no, trade_no_cap);
    }
    return 1;
}

#else /* 非 Windows 环境下不启用支付宝沙箱（仅保留可编译的占位实现） */

static int alipay_error_retryable(const char *err) {
    (void)err;
    return 0;
}

static int alipay_precreate(const char *order_id, int total_cents, const char *title,
                            char *qr, size_t qr_cap, char *err, size_t err_cap) {
    (void)order_id; (void)total_cents; (void)title; (void)qr; (void)qr_cap;
    snprintf(err, err_cap, "当前构建不支持支付宝沙箱，请在 Windows 环境运行");
    return 0;
}

static int alipay_query_paid(const char *order_id, int *paid, char *trade_no, size_t trade_no_cap,
                             char *err, size_t err_cap) {
    (void)order_id; (void)paid; (void)trade_no; (void)trade_no_cap;
    snprintf(err, err_cap, "当前构建不支持支付宝沙箱，请在 Windows 环境运行");
    return 0;
}

#endif

static int alipay_query_paid_retry(const char *order_id, int *paid, char *trade_no, size_t trade_no_cap,
                                   char *err, size_t err_cap) {
    int attempt, ok = 0;
    for (attempt = 0; attempt < 3; attempt++) {
        if (attempt > 0) {
#ifdef _WIN32
            Sleep(250);
#else
            usleep(250000);
#endif
        }
        err[0] = 0;
        ok = alipay_query_paid(order_id, paid, trade_no, trade_no_cap, err, err_cap);
        if (ok) return 1;
        if (!alipay_error_retryable(err)) return 0;
    }
    return 0;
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

static size_t output_product_obj(const Product *p, char *out, size_t cap) {
    char name[256], desc[256], image[256], badge[128], btype[64], cat[64];
    json_escape(p->name, name, sizeof name);
    json_escape(p->desc, desc, sizeof desc);
    json_escape(p->image, image, sizeof image);
    json_escape(p->badge, badge, sizeof badge);
    json_escape(p->badge_type, btype, sizeof btype);
    json_escape(p->category, cat, sizeof cat);
    return (size_t)snprintf(out, cap,
        "{\"id\":\"%s\",\"name\":\"%s\",\"desc\":\"%s\",\"image\":\"%s\","
        "\"category\":\"%s\",\"badge\":\"%s\",\"badgeType\":\"%s\","
        "\"price\":%d,\"oldPrice\":%d,\"sales\":%d,\"stock\":%d}",
        p->id, name, desc, image, cat, badge, btype,
        p->price, p->old_price, p->sales, p->stock);
}

static void output_products(char *out, size_t cap) {
    size_t n = 0;
    int i;
    n += (size_t)snprintf(out + n, cap - n, "{\"products\":[");
    for (i = 0; i < PRODUCT_COUNT; i++) {
        if (i) n += (size_t)snprintf(out + n, cap - n, ",");
        n += output_product_obj(&PRODUCTS[i], out + n, cap - n);
    }
    snprintf(out + n, cap - n, "]}");
}

static size_t output_address_obj(const Address *a, char *out, size_t cap) {
    char name[192], phone[96], region[288], detail[448];
    json_escape(a->name, name, sizeof name);
    json_escape(a->phone, phone, sizeof phone);
    json_escape(a->region, region, sizeof region);
    json_escape(a->detail, detail, sizeof detail);
    return (size_t)snprintf(out, cap,
        "{\"id\":\"%s\",\"name\":\"%s\",\"phone\":\"%s\",\"region\":\"%s\",\"detail\":\"%s\",\"isDefault\":%d}",
        a->id, name, phone, region, detail, a->is_default);
}

static void output_addresses(sock_t s, const char *account) {
    static char out[65536];
    size_t n = 0;
    int i, first = 1;
    n += (size_t)snprintf(out + n, sizeof out - n, "{\"addresses\":[");
    for (i = 0; i < g_addr_count; i++) {
        if (strcmp(g_addrs[i].account, account) != 0) continue;
        if (!first) n += (size_t)snprintf(out + n, sizeof out - n, ",");
        first = 0;
        n += output_address_obj(&g_addrs[i], out + n, sizeof out - n);
    }
    snprintf(out + n, sizeof out - n, "]}");
    respond_json(s, 200, "OK", out);
}

static size_t output_order_obj(const Order *o, char *out, size_t cap) {
    size_t n = 0;
    int count = 0, first = 1;
    char an[192], ap[96], ar[288], ad[448], tn[160];
    const char *p = o->items;
    const char *pm = (o->pay_method[0] && strcmp(o->pay_method, "balance") != 0) ? o->pay_method : "balance";
    json_escape(o->addr_name, an, sizeof an);
    json_escape(o->addr_phone, ap, sizeof ap);
    json_escape(o->addr_region, ar, sizeof ar);
    json_escape(o->addr_detail, ad, sizeof ad);
    json_escape(o->trade_no, tn, sizeof tn);
    n += (size_t)snprintf(out + n, cap - n,
        "{\"id\":\"%s\",\"status\":\"%s\",\"createdAt\":\"%s\",\"total\":%d,\"payMethod\":\"%s\",\"paid\":%s,\"tradeNo\":\"%s\",\"items\":[",
        o->id, o->status, o->created, o->total, pm, o->paid ? "true" : "false", tn);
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
                char nm[256], im[256];
                json_escape(prod->name, nm, sizeof nm);
                json_escape(prod->image, im, sizeof im);
                if (!first) n += (size_t)snprintf(out + n, cap - n, ",");
                first = 0;
                n += (size_t)snprintf(out + n, cap - n,
                    "{\"id\":\"%s\",\"name\":\"%s\",\"price\":%d,\"image\":\"%s\",\"qty\":%d}",
                    prod->id, nm, prod->price, im, qty);
                count += qty;
            }
        }
        if (!comma) break;
        p = comma + 1;
    }
    n += (size_t)snprintf(out + n, cap - n,
        "],\"count\":%d,\"address\":{\"name\":\"%s\",\"phone\":\"%s\",\"region\":\"%s\",\"detail\":\"%s\"}}",
        count, an, ap, ar, ad);
    return n;
}

static void output_orders(sock_t s, const char *account) {
    static char out[131072];
    size_t n = 0;
    int i, first = 1;
    n += (size_t)snprintf(out + n, sizeof out - n, "{\"orders\":[");
    for (i = g_order_count - 1; i >= 0; i--) {
        if (strcmp(g_orders[i].account, account) != 0) continue;
        if (!first) n += (size_t)snprintf(out + n, sizeof out - n, ",");
        first = 0;
        n += output_order_obj(&g_orders[i], out + n, sizeof out - n);
    }
    snprintf(out + n, sizeof out - n, "]}");
    respond_json(s, 200, "OK", out);
}

static void output_user(const User *u, char *out, size_t cap) {
    char name[256], phone[64], acc[128], uid[64], idno[64];
    long long yuan = u->balance / 100;
    long long cent = u->balance % 100;
    if (cent < 0) cent = -cent;
    json_escape(u->name, name, sizeof name);
    json_escape(u->phone, phone, sizeof phone);
    json_escape(u->account, acc, sizeof acc);
    json_escape(u->uid, uid, sizeof uid);
    json_escape(u->id_no, idno, sizeof idno);
    snprintf(out, cap,
        "{\"account\":\"%s\",\"name\":\"%s\",\"phone\":\"%s\",\"uid\":\"%s\","
        "\"balance\":%lld.%02lld,\"balanceCents\":%lld,\"idType\":\"IDENTITY_CARD\",\"idNo\":\"%s\"}",
        acc, name, phone, uid, yuan, cent, u->balance, idno);
}

static void output_auth_ok(sock_t s, const User *u) {
    char token[TOKEN_LEN];
    char user_json[768];
    char out[1280];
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

static Token *admin_token(Request *req) {
    Token *t = find_token(req->auth);
    if (!t || !t->is_admin) return NULL;
    return t;
}

static int order_effectively_paid(const Order *o) {
    if (strcmp(o->pay_method, "alipay") == 0) return o->paid ? 1 : 0;
    return strcmp(o->status, "done") == 0;
}

static const char *order_display_status(const Order *o) {
    if (strcmp(o->status, "pending") == 0) {
        if (strcmp(o->pay_method, "alipay") == 0 && !o->paid) return "unpaid";
        return "pending_ship";
    }
    return o->status;
}

static size_t output_admin_order_obj(const Order *o, char *out, size_t cap) {
    size_t n = 0;
    int count = 0, first = 1;
    char an[192], ap[96], ar[288], ad[448], tn[160], acc[128], buyer[256];
    const char *p = o->items;
    const char *pm = (o->pay_method[0] && strcmp(o->pay_method, "balance") != 0) ? o->pay_method : "balance";
    User *u = find_user(o->account);
    json_escape(o->addr_name, an, sizeof an);
    json_escape(o->addr_phone, ap, sizeof ap);
    json_escape(o->addr_region, ar, sizeof ar);
    json_escape(o->addr_detail, ad, sizeof ad);
    json_escape(o->trade_no, tn, sizeof tn);
    json_escape(o->account, acc, sizeof acc);
    json_escape(u ? u->name : o->account, buyer, sizeof buyer);
    n += (size_t)snprintf(out + n, cap - n,
        "{\"account\":\"%s\",\"buyerName\":\"%s\",\"id\":\"%s\",\"status\":\"%s\",\"displayStatus\":\"%s\","
        "\"createdAt\":\"%s\",\"total\":%d,\"payMethod\":\"%s\",\"paid\":%s,\"tradeNo\":\"%s\",\"items\":[",
        acc, buyer, o->id, o->status, order_display_status(o), o->created, o->total, pm,
        o->paid ? "true" : "false", tn);
    while (*p) {
        char pid[32] = {0};
        int qty = 0;
        const char *comma = strchr(p, ',');
        char seg[64];
        size_t seg_len = comma ? (size_t)(comma - p) : strlen(p);
        if (seg_len >= sizeof seg) seg_len = sizeof seg - 1;
        memcpy(seg, p, seg_len); seg[seg_len] = 0;
        if (sscanf(seg, "%31[^:]:%d", pid, &qty) == 2) {
            Product *prod = find_product(pid);
            if (prod && qty > 0) {
                char nm[256], im[256];
                json_escape(prod->name, nm, sizeof nm);
                json_escape(prod->image, im, sizeof im);
                if (!first) n += (size_t)snprintf(out + n, cap - n, ",");
                first = 0;
                n += (size_t)snprintf(out + n, cap - n,
                    "{\"id\":\"%s\",\"name\":\"%s\",\"price\":%d,\"image\":\"%s\",\"qty\":%d}",
                    prod->id, nm, prod->price, im, qty);
                count += qty;
            }
        }
        if (!comma) break;
        p = comma + 1;
    }
    n += (size_t)snprintf(out + n, cap - n,
        "],\"count\":%d,\"address\":{\"name\":\"%s\",\"phone\":\"%s\",\"region\":\"%s\",\"detail\":\"%s\"}}",
        count, an, ap, ar, ad);
    return n;
}

static void output_admin_orders(sock_t s) {
    static char out[1048576];
    size_t n = 0;
    int i, first = 1;
    n += (size_t)snprintf(out + n, sizeof out - n, "{\"orders\":[");
    for (i = g_order_count - 1; i >= 0; i--) {
        if (!first) n += (size_t)snprintf(out + n, sizeof out - n, ",");
        first = 0;
        n += output_admin_order_obj(&g_orders[i], out + n, sizeof out - n);
    }
    snprintf(out + n, sizeof out - n, "]}");
    respond_json(s, 200, "OK", out);
}

static void output_admin_overview(sock_t s, int days) {
    static char out[131072];
    size_t n = 0;
    char dates[31][11], labels[31][8];
    int day_orders[31], i, j;
    long long day_paid[31];
    long long paid_cents = 0, total_balance = 0;
    int paid_order_count = 0, pending_ship = 0, unpaid = 0, shipped = 0, done = 0, cancelled = 0;
    int low_stock = 0;
    long long prod_qty[PRODUCT_COUNT], prod_amt[PRODUCT_COUNT];
    int prod_order[PRODUCT_COUNT];
    long long user_paid[MAX_USERS];
    int user_orders[MAX_USERS], user_order_idx[MAX_USERS];
    time_t now = time(NULL);
    struct tm t0;
    time_t today;
    int top_prod = 0, top_user = 0;

    if (days < 1) days = 1;
    if (days > 31) days = 31;
    memset(day_orders, 0, sizeof day_orders);
    memset(day_paid, 0, sizeof day_paid);
    memset(prod_qty, 0, sizeof prod_qty);
    memset(prod_amt, 0, sizeof prod_amt);
    memset(user_paid, 0, sizeof user_paid);
    memset(user_orders, 0, sizeof user_orders);

    t0 = *localtime(&now);
    t0.tm_hour = 0; t0.tm_min = 0; t0.tm_sec = 0;
    today = mktime(&t0);
    for (i = 0; i < days; i++) {
        time_t d = today - (time_t)(days - 1 - i) * 86400;
        struct tm *tmp = localtime(&d);
        strftime(dates[i], sizeof dates[i], "%Y-%m-%d", tmp);
        strftime(labels[i], sizeof labels[i], "%m-%d", tmp);
    }

    for (i = 0; i < g_user_count; i++) {
        total_balance += g_users[i].balance;
        user_order_idx[i] = i;
        user_paid[i] = 0;
        user_orders[i] = 0;
    }
    for (i = 0; i < PRODUCT_COUNT; i++) {
        prod_order[i] = i;
        if (PRODUCTS[i].stock <= 20) low_stock++;
    }

    for (i = 0; i < g_order_count; i++) {
        Order *o = &g_orders[i];
        int is_paid = order_effectively_paid(o);
        if (is_paid) {
            paid_cents += (long long)o->total * 100;
            paid_order_count++;
        }
        if (strcmp(o->status, "pending") == 0) {
            if (strcmp(o->pay_method, "alipay") == 0 && !o->paid) unpaid++;
            else pending_ship++;
        } else if (strcmp(o->status, "shipped") == 0) shipped++;
        else if (strcmp(o->status, "done") == 0) done++;
        else if (strcmp(o->status, "cancelled") == 0) cancelled++;

        for (j = 0; j < days; j++) {
            if (strncmp(o->created, dates[j], 10) == 0) {
                day_orders[j]++;
                if (is_paid) day_paid[j] += (long long)o->total * 100;
                break;
            }
        }

        if (is_paid) {
            const char *p = o->items;
            int uid = -1;
            for (j = 0; j < g_user_count; j++) {
                if (strcmp(g_users[j].account, o->account) == 0) { uid = j; break; }
            }
            if (uid >= 0) {
                user_paid[uid] += (long long)o->total * 100;
                user_orders[uid]++;
            }
            while (*p) {
                char pid[32] = {0}, seg[64];
                int q = 0;
                const char *comma = strchr(p, ',');
                size_t seg_len = comma ? (size_t)(comma - p) : strlen(p);
                if (seg_len >= sizeof seg) seg_len = sizeof seg - 1;
                memcpy(seg, p, seg_len); seg[seg_len] = 0;
                if (sscanf(seg, "%31[^:]:%d", pid, &q) == 2) {
                    for (j = 0; j < PRODUCT_COUNT; j++) {
                        if (strcmp(PRODUCTS[j].id, pid) == 0 && q > 0) {
                            prod_qty[j] += q;
                            prod_amt[j] += (long long)PRODUCTS[j].price * q * 100;
                            break;
                        }
                    }
                }
                if (!comma) break;
                p = comma + 1;
            }
        }
    }

    /* 热销商品排序（按有效支付金额倒序） */
    for (i = 0; i < PRODUCT_COUNT; i++) {
        int best = i;
        for (j = i + 1; j < PRODUCT_COUNT; j++) {
            if (prod_amt[prod_order[j]] > prod_amt[prod_order[best]] ||
                (prod_amt[prod_order[j]] == prod_amt[prod_order[best]] &&
                 prod_qty[prod_order[j]] > prod_qty[prod_order[best]])) best = j;
        }
        if (best != i) {
            int tmp = prod_order[i]; prod_order[i] = prod_order[best]; prod_order[best] = tmp;
        }
        if (prod_qty[prod_order[i]] > 0 && top_prod < 8) top_prod++;
    }
    /* 用户消费排行 */
    for (i = 0; i < g_user_count; i++) {
        int best = i;
        for (j = i + 1; j < g_user_count; j++) {
            if (user_paid[user_order_idx[j]] > user_paid[user_order_idx[best]]) best = j;
        }
        if (best != i) {
            int tmp = user_order_idx[i]; user_order_idx[i] = user_order_idx[best]; user_order_idx[best] = tmp;
        }
        if (user_paid[user_order_idx[i]] > 0 && top_user < 8) top_user++;
    }

    n += (size_t)snprintf(out + n, sizeof out - n, "{\"range\":{\"days\":%d,\"startDate\":\"%s\",\"endDate\":\"%s\"},",
        days, dates[0], dates[days - 1]);
    n += (size_t)snprintf(out + n, sizeof out - n,
        "\"summary\":{\"orderCount\":%d,\"paidAmountCents\":%lld,\"paidOrderCount\":%d,"
        "\"userCount\":%d,\"pendingShipCount\":%d,\"pendingPayCount\":%d,\"productCount\":%d,"
        "\"lowStockCount\":%d,\"totalBalanceCents\":%lld,\"doneCount\":%d,\"shippedCount\":%d,\"cancelledCount\":%d},",
        g_order_count, paid_cents, paid_order_count, g_user_count, pending_ship, unpaid,
        PRODUCT_COUNT, low_stock, total_balance, done, shipped, cancelled);

    n += (size_t)snprintf(out + n, sizeof out - n, "\"trend\":[");
    for (i = 0; i < days; i++) {
        if (i) n += (size_t)snprintf(out + n, sizeof out - n, ",");
        n += (size_t)snprintf(out + n, sizeof out - n,
            "{\"date\":\"%s\",\"label\":\"%s\",\"orders\":%d,\"paidAmountCents\":%lld}",
            dates[i], labels[i], day_orders[i], day_paid[i]);
    }
    n += (size_t)snprintf(out + n, sizeof out - n,
        "],\"statusDistribution\":["
        "{\"key\":\"unpaid\",\"label\":\"待支付\",\"count\":%d},"
        "{\"key\":\"pending_ship\",\"label\":\"待发货\",\"count\":%d},"
        "{\"key\":\"shipped\",\"label\":\"已发货\",\"count\":%d},"
        "{\"key\":\"done\",\"label\":\"已完成\",\"count\":%d},"
        "{\"key\":\"cancelled\",\"label\":\"已取消\",\"count\":%d}],",
        unpaid, pending_ship, shipped, done, cancelled);

    n += (size_t)snprintf(out + n, sizeof out - n, "\"topProducts\":[");
    for (i = 0; i < top_prod; i++) {
        Product *p = &PRODUCTS[prod_order[i]];
        char nm[256], im[256];
        json_escape(p->name, nm, sizeof nm);
        json_escape(p->image, im, sizeof im);
        if (i) n += (size_t)snprintf(out + n, sizeof out - n, ",");
        n += (size_t)snprintf(out + n, sizeof out - n,
            "{\"id\":\"%s\",\"name\":\"%s\",\"image\":\"%s\",\"qty\":%lld,\"amountCents\":%lld}",
            p->id, nm, im, prod_qty[prod_order[i]], prod_amt[prod_order[i]]);
    }
    n += (size_t)snprintf(out + n, sizeof out - n, "],\"topUsers\":[");
    for (i = 0; i < top_user; i++) {
        User *u = &g_users[user_order_idx[i]];
        char acc[128], nm[256], ph[96];
        json_escape(u->account, acc, sizeof acc);
        json_escape(u->name, nm, sizeof nm);
        json_escape(u->phone, ph, sizeof ph);
        if (i) n += (size_t)snprintf(out + n, sizeof out - n, ",");
        n += (size_t)snprintf(out + n, sizeof out - n,
            "{\"account\":\"%s\",\"name\":\"%s\",\"phone\":\"%s\",\"amountCents\":%lld,\"orderCount\":%d}",
            acc, nm, ph, user_paid[user_order_idx[i]], user_orders[user_order_idx[i]]);
    }
    n += (size_t)snprintf(out + n, sizeof out - n, "],\"recentOrders\":[");
    {
        int shown = 0;
        for (i = g_order_count - 1; i >= 0 && shown < 6; i--, shown++) {
            if (shown) n += (size_t)snprintf(out + n, sizeof out - n, ",");
            n += output_admin_order_obj(&g_orders[i], out + n, sizeof out - n);
        }
    }
    snprintf(out + n, sizeof out - n, "]}");
    respond_json(s, 200, "OK", out);
}

static void output_admin_products(sock_t s) {
    static char out[65536];
    size_t n = 0;
    long long sold_qty[PRODUCT_COUNT], sold_amt[PRODUCT_COUNT];
    long long inventory_value = 0;
    int low_stock = 0, i, j;
    memset(sold_qty, 0, sizeof sold_qty);
    memset(sold_amt, 0, sizeof sold_amt);
    for (i = 0; i < PRODUCT_COUNT; i++) {
        inventory_value += (long long)PRODUCTS[i].price * PRODUCTS[i].stock * 100;
        if (PRODUCTS[i].stock <= 20) low_stock++;
    }
    for (i = 0; i < g_order_count; i++) {
        Order *o = &g_orders[i];
        const char *p;
        if (!order_effectively_paid(o)) continue;
        p = o->items;
        while (*p) {
            char pid[32] = {0}, seg[64];
            int q = 0;
            const char *comma = strchr(p, ',');
            size_t seg_len = comma ? (size_t)(comma - p) : strlen(p);
            if (seg_len >= sizeof seg) seg_len = sizeof seg - 1;
            memcpy(seg, p, seg_len); seg[seg_len] = 0;
            if (sscanf(seg, "%31[^:]:%d", pid, &q) == 2) {
                for (j = 0; j < PRODUCT_COUNT; j++) {
                    if (strcmp(PRODUCTS[j].id, pid) == 0 && q > 0) {
                        sold_qty[j] += q;
                        sold_amt[j] += (long long)PRODUCTS[j].price * q * 100;
                        break;
                    }
                }
            }
            if (!comma) break;
            p = comma + 1;
        }
    }
    n += (size_t)snprintf(out + n, sizeof out - n,
        "{\"summary\":{\"productCount\":%d,\"lowStockCount\":%d,\"inventoryValueCents\":%lld},\"products\":[",
        PRODUCT_COUNT, low_stock, inventory_value);
    for (i = 0; i < PRODUCT_COUNT; i++) {
        Product *p = &PRODUCTS[i];
        char nm[256], desc[256], im[256], badge[128], btype[64], cat[64];
        json_escape(p->name, nm, sizeof nm);
        json_escape(p->desc, desc, sizeof desc);
        json_escape(p->image, im, sizeof im);
        json_escape(p->badge, badge, sizeof badge);
        json_escape(p->badge_type, btype, sizeof btype);
        json_escape(p->category, cat, sizeof cat);
        if (i) n += (size_t)snprintf(out + n, sizeof out - n, ",");
        n += (size_t)snprintf(out + n, sizeof out - n,
            "{\"id\":\"%s\",\"name\":\"%s\",\"desc\":\"%s\",\"image\":\"%s\",\"category\":\"%s\","
            "\"badge\":\"%s\",\"badgeType\":\"%s\",\"price\":%d,\"oldPrice\":%d,\"sales\":%d,\"stock\":%d,"
            "\"soldQty\":%lld,\"salesAmountCents\":%lld}",
            p->id, nm, desc, im, cat, badge, btype, p->price, p->old_price, p->sales, p->stock,
            sold_qty[i], sold_amt[i]);
    }
    snprintf(out + n, sizeof out - n, "]}");
    respond_json(s, 200, "OK", out);
}

static void output_admin_users(sock_t s) {
    static char out[524288];
    size_t n = 0;
    long long total_balance = 0, total_spent = 0;
    int total_orders = 0, i, j;
    for (i = 0; i < g_user_count; i++) total_balance += g_users[i].balance;
    for (i = 0; i < g_order_count; i++) total_orders++;
    n += (size_t)snprintf(out + n, sizeof out - n,
        "{\"summary\":{\"userCount\":%d,\"totalBalanceCents\":%lld,\"orderCount\":%d},\"users\":[",
        g_user_count, total_balance, total_orders);
    for (i = 0; i < g_user_count; i++) {
        User *u = &g_users[i];
        int order_count = 0;
        long long spent = 0;
        char last[ORDER_TIME_LEN] = "";
        char acc[128], nm[256], ph[96], uid[64], idno[64], last_esc[96];
        for (j = 0; j < g_order_count; j++) {
            Order *o = &g_orders[j];
            if (strcmp(o->account, u->account) != 0) continue;
            if (strcmp(o->status, "cancelled") != 0) order_count++;
            if (order_effectively_paid(o)) spent += (long long)o->total * 100;
            if (strcmp(o->created, last) > 0) strncpy(last, o->created, sizeof last - 1);
        }
        total_spent += spent;
        json_escape(u->account, acc, sizeof acc);
        json_escape(u->name, nm, sizeof nm);
        json_escape(u->phone, ph, sizeof ph);
        json_escape(u->uid, uid, sizeof uid);
        json_escape(u->id_no, idno, sizeof idno);
        json_escape(last, last_esc, sizeof last_esc);
        if (i) n += (size_t)snprintf(out + n, sizeof out - n, ",");
        n += (size_t)snprintf(out + n, sizeof out - n,
            "{\"account\":\"%s\",\"name\":\"%s\",\"phone\":\"%s\",\"uid\":\"%s\",\"idNo\":\"%s\","
            "\"balanceCents\":%lld,\"balance\":%lld.%02lld,\"orderCount\":%d,\"spentCents\":%lld,\"lastOrderAt\":\"%s\"}",
            acc, nm, ph, uid, idno, u->balance, u->balance / 100, (u->balance % 100 + 100) % 100,
            order_count, spent, last_esc);
    }
    n += (size_t)snprintf(out + n, sizeof out - n, "],\"totalSpentCents\":%lld}", total_spent);
    respond_json(s, 200, "OK", out);
}

static void output_admin_recharges(sock_t s) {
    static char out[131072];
    size_t n = 0;
    long long paid_total = 0;
    int i, first = 1, paid_count = 0;
    n += (size_t)snprintf(out + n, sizeof out - n, "{\"recharges\":[");
    for (i = g_recharge_count - 1; i >= 0; i--) {
        Recharge *r = &g_recharges[i];
        User *u = find_user(r->account);
        char acc[128], nm[256], tn[160];
        if (r->paid) { paid_total += r->amount_cents; paid_count++; }
        json_escape(r->account, acc, sizeof acc);
        json_escape(u ? u->name : r->account, nm, sizeof nm);
        json_escape(r->trade_no, tn, sizeof tn);
        if (!first) n += (size_t)snprintf(out + n, sizeof out - n, ",");
        first = 0;
        n += (size_t)snprintf(out + n, sizeof out - n,
            "{\"id\":\"%s\",\"account\":\"%s\",\"buyerName\":\"%s\",\"amountCents\":%d,"
            "\"paid\":%s,\"createdAt\":\"%s\",\"tradeNo\":\"%s\"}",
            r->id, acc, nm, r->amount_cents, r->paid ? "true" : "false", r->created, tn);
    }
    n += (size_t)snprintf(out + n, sizeof out - n,
        "],\"summary\":{\"count\":%d,\"paidCount\":%d,\"paidTotalCents\":%lld}}",
        g_recharge_count, paid_count, paid_total);
    respond_json(s, 200, "OK", out);
}

static const char *mime_for_path(const char *path) {
    const char *dot = strrchr(path, '.');
    if (!dot) return "application/octet-stream";
    if (str_ncmp_ci(dot, ".html", 5) == 0) return "text/html; charset=utf-8";
    if (str_ncmp_ci(dot, ".css", 4) == 0) return "text/css; charset=utf-8";
    if (str_ncmp_ci(dot, ".js", 3) == 0) return "application/javascript; charset=utf-8";
    if (str_ncmp_ci(dot, ".json", 5) == 0) return "application/json; charset=utf-8";
    if (str_ncmp_ci(dot, ".png", 4) == 0) return "image/png";
    if (str_ncmp_ci(dot, ".jpg", 4) == 0 || str_ncmp_ci(dot, ".jpeg", 5) == 0) return "image/jpeg";
    if (str_ncmp_ci(dot, ".gif", 4) == 0) return "image/gif";
    if (str_ncmp_ci(dot, ".svg", 4) == 0) return "image/svg+xml";
    if (str_ncmp_ci(dot, ".webp", 5) == 0) return "image/webp";
    if (str_ncmp_ci(dot, ".ico", 4) == 0) return "image/x-icon";
    return "application/octet-stream";
}

static int serve_static_file(sock_t s, const char *req_path) {
    const char *roots[2] = { "../e_commerce_website-src", "e_commerce_website-src" };
    char rel[512], full[1024], header[512];
    long size;
    size_t sent;
    FILE *fp = NULL;
    char *buf;
    int i;
    const char *mime;

    if (strstr(req_path, "..") || strchr(req_path, '\\')) return 0;
    if (strcmp(req_path, "/") == 0) {
        snprintf(rel, sizeof rel, "/index.html");
    } else {
        snprintf(rel, sizeof rel, "%s", req_path);
    }

    for (i = 0; i < 2 && !fp; i++) {
        snprintf(full, sizeof full, "%s%s", roots[i], rel);
        fp = fopen(full, "rb");
    }
    if (!fp) return 0;

    fseek(fp, 0, SEEK_END);
    size = ftell(fp);
    fseek(fp, 0, SEEK_SET);
    if (size < 0 || size > 64 * 1024 * 1024) {
        fclose(fp);
        return 0;
    }
    buf = (char *)malloc((size_t)size + 1);
    if (!buf) {
        fclose(fp);
        return 0;
    }
    sent = fread(buf, 1, (size_t)size, fp);
    fclose(fp);

    mime = mime_for_path(rel);
    snprintf(header, sizeof header,
        "HTTP/1.1 200 OK\r\n"
        "Content-Type: %s\r\n"
        "Content-Length: %lu\r\n"
        "Access-Control-Allow-Origin: *\r\n"
        "Cache-Control: no-cache\r\n"
        "Connection: close\r\n\r\n",
        mime, (unsigned long)sent);
    send_all(s, header, strlen(header));
    send_all(s, buf, sent);
    free(buf);
    return 1;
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

    /* ------------------------------ 商家后台 API ------------------------------ */
    if (strcmp(req.path, "/api/admin/login") == 0 && strcmp(req.method, "POST") == 0) {
        char account[ACC_LEN] = {0}, password[128] = {0}, hash[HASH_LEN] = {0}, token[TOKEN_LEN] = {0};
        char acc_esc[128], out[512];
        if (!json_get_string(req.body, "account", account, sizeof account) ||
            !json_get_string(req.body, "password", password, sizeof password)) {
            respond_json(s, 400, "Bad Request", "{\"error\":\"请输入管理员账号和密码\"}");
            return;
        }
        hash_to_str(password, hash, sizeof hash);
        if (strcmp(account, g_admin_account) != 0 || strcmp(hash, g_admin_hash) != 0) {
            respond_json(s, 401, "Unauthorized", "{\"error\":\"管理员账号或密码错误\"}");
            return;
        }
        new_token_ex(g_admin_account, 1, token, sizeof token);
        json_escape(g_admin_account, acc_esc, sizeof acc_esc);
        snprintf(out, sizeof out, "{\"token\":\"%s\",\"admin\":{\"account\":\"%s\"}}", token, acc_esc);
        respond_json(s, 200, "OK", out);
        return;
    }

    if (strcmp(req.path, "/api/admin/logout") == 0 && strcmp(req.method, "POST") == 0) {
        revoke_token(req.auth);
        respond_json(s, 200, "OK", "{\"ok\":true}");
        return;
    }

    if (strcmp(req.path, "/api/admin/me") == 0 && strcmp(req.method, "GET") == 0) {
        char acc_esc[128], out[256];
        if (!admin_token(&req)) { respond_json(s, 401, "Unauthorized", "{\"error\":\"请先登录管理员账号\"}"); return; }
        json_escape(g_admin_account, acc_esc, sizeof acc_esc);
        snprintf(out, sizeof out, "{\"admin\":{\"account\":\"%s\"}}", acc_esc);
        respond_json(s, 200, "OK", out);
        return;
    }

    if (strcmp(req.path, "/api/admin/password") == 0 && strcmp(req.method, "POST") == 0) {
        char oldp[128] = {0}, newp[128] = {0}, oldhash[HASH_LEN] = {0};
        int i;
        if (!admin_token(&req)) { respond_json(s, 401, "Unauthorized", "{\"error\":\"请先登录管理员账号\"}"); return; }
        if (!json_get_string(req.body, "oldPassword", oldp, sizeof oldp) ||
            !json_get_string(req.body, "newPassword", newp, sizeof newp)) {
            respond_json(s, 400, "Bad Request", "{\"error\":\"请填写原密码和新密码\"}");
            return;
        }
        hash_to_str(oldp, oldhash, sizeof oldhash);
        if (strcmp(oldhash, g_admin_hash) != 0) {
            respond_json(s, 400, "Bad Request", "{\"error\":\"原密码不正确\"}");
            return;
        }
        if (strlen(newp) < 6 || strlen(newp) > 64) {
            respond_json(s, 400, "Bad Request", "{\"error\":\"新密码长度需为 6~64 位\"}");
            return;
        }
        hash_to_str(newp, g_admin_hash, sizeof g_admin_hash);
        save_admin();
        for (i = 0; i < g_token_count; ) {
            if (g_tokens[i].is_admin && strcmp(g_tokens[i].token, req.auth) != 0) {
                int j;
                for (j = i; j + 1 < g_token_count; j++) g_tokens[j] = g_tokens[j + 1];
                g_token_count--;
            } else i++;
        }
        save_tokens();
        respond_json(s, 200, "OK", "{\"ok\":true}");
        return;
    }

    if (strcmp(req.path, "/api/admin/overview") == 0 && strcmp(req.method, "GET") == 0) {
        const char *dv;
        int days = 7;
        if (!admin_token(&req)) { respond_json(s, 401, "Unauthorized", "{\"error\":\"请先登录管理员账号\"}"); return; }
        dv = query_value(&req, "days");
        if (dv && *dv) days = atoi(dv);
        output_admin_overview(s, days);
        return;
    }

    if (strcmp(req.path, "/api/admin/orders") == 0 && strcmp(req.method, "GET") == 0) {
        if (!admin_token(&req)) { respond_json(s, 401, "Unauthorized", "{\"error\":\"请先登录管理员账号\"}"); return; }
        output_admin_orders(s);
        return;
    }

    if (strcmp(req.path, "/api/admin/order/action") == 0 && strcmp(req.method, "POST") == 0) {
        char id[ORDER_ID_LEN] = {0}, action[16] = {0};
        Order *o = NULL;
        int i;
        if (!admin_token(&req)) { respond_json(s, 401, "Unauthorized", "{\"error\":\"请先登录管理员账号\"}"); return; }
        if (!json_get_string(req.body, "id", id, sizeof id) ||
            !json_get_string(req.body, "action", action, sizeof action)) {
            respond_json(s, 400, "Bad Request", "{\"error\":\"参数错误\"}");
            return;
        }
        for (i = 0; i < g_order_count; i++) {
            if (strcmp(g_orders[i].id, id) == 0) { o = &g_orders[i]; break; }
        }
        if (!o) { respond_json(s, 404, "Not Found", "{\"error\":\"订单不存在\"}"); return; }
        if (strcmp(action, "ship") == 0 && strcmp(o->status, "pending") == 0) {
            if (strcmp(o->pay_method, "alipay") == 0 && !o->paid) {
                respond_json(s, 400, "Bad Request", "{\"error\":\"支付宝订单尚未支付，不能发货\"}");
                return;
            }
            strcpy(o->status, "shipped");
        } else if (strcmp(action, "receive") == 0 && strcmp(o->status, "shipped") == 0) {
            if (strcmp(o->pay_method, "alipay") == 0) {
                if (!o->paid) {
                    respond_json(s, 400, "Bad Request", "{\"error\":\"支付宝订单尚未支付\"}");
                    return;
                }
            } else {
                User *buyer = find_user(o->account);
                long long cost = (long long)o->total * 100;
                if (!buyer) { respond_json(s, 404, "Not Found", "{\"error\":\"订单用户不存在\"}"); return; }
                if (buyer->balance < cost) {
                    char msg[256];
                    snprintf(msg, sizeof msg,
                        "{\"error\":\"用户余额不足，需支付 ¥%lld.%02lld，当前余额 ¥%lld.%02lld\"}",
                        cost / 100, cost % 100, buyer->balance / 100, buyer->balance % 100);
                    respond_json(s, 400, "Bad Request", msg);
                    return;
                }
                buyer->balance -= cost;
                save_users();
            }
            strcpy(o->status, "done");
        } else if (strcmp(action, "cancel") == 0 && strcmp(o->status, "pending") == 0) {
            if (strcmp(o->pay_method, "alipay") == 0 && o->paid) {
                respond_json(s, 400, "Bad Request", "{\"error\":\"订单已支付，暂不支持取消\"}");
                return;
            }
            strcpy(o->status, "cancelled");
            stock_adjust_items(o->items, +1);
        } else {
            respond_json(s, 400, "Bad Request", "{\"error\":\"当前订单状态不可执行该操作\"}");
            return;
        }
        save_orders();
        {
            char obj[4096], out[4600];
            output_admin_order_obj(o, obj, sizeof obj);
            snprintf(out, sizeof out, "{\"ok\":true,\"order\":%s}", obj);
            respond_json(s, 200, "OK", out);
        }
        return;
    }

    if (strcmp(req.path, "/api/admin/products") == 0 && strcmp(req.method, "GET") == 0) {
        if (!admin_token(&req)) { respond_json(s, 401, "Unauthorized", "{\"error\":\"请先登录管理员账号\"}"); return; }
        output_admin_products(s);
        return;
    }

    if (strcmp(req.path, "/api/admin/product/update") == 0 && strcmp(req.method, "POST") == 0) {
        char id[32] = {0};
        int v, changed = 0;
        Product *p;
        if (!admin_token(&req)) { respond_json(s, 401, "Unauthorized", "{\"error\":\"请先登录管理员账号\"}"); return; }
        if (!json_get_string(req.body, "id", id, sizeof id) || !(p = find_product(id))) {
            respond_json(s, 404, "Not Found", "{\"error\":\"商品不存在\"}");
            return;
        }
        if (json_get_int(req.body, "price", &v)) {
            if (v < 1 || v > 1000000) { respond_json(s, 400, "Bad Request", "{\"error\":\"售价需在 1 ~ 1,000,000 元之间\"}"); return; }
            p->price = v; changed = 1;
        }
        if (json_get_int(req.body, "oldPrice", &v)) {
            if (v < 0 || v > 1000000) { respond_json(s, 400, "Bad Request", "{\"error\":\"原价需在 0 ~ 1,000,000 元之间\"}"); return; }
            p->old_price = v; changed = 1;
        }
        if (json_get_int(req.body, "stock", &v)) {
            if (v < 0 || v > 10000000) { respond_json(s, 400, "Bad Request", "{\"error\":\"库存需在 0 ~ 10,000,000 之间\"}"); return; }
            p->stock = v; changed = 1;
        }
        if (!changed) { respond_json(s, 400, "Bad Request", "{\"error\":\"没有需要保存的修改\"}"); return; }
        save_products();
        {
            char obj[1024], out[1280];
            output_product_obj(p, obj, sizeof obj);
            snprintf(out, sizeof out, "{\"ok\":true,\"product\":%s}", obj);
            respond_json(s, 200, "OK", out);
        }
        return;
    }

    if (strcmp(req.path, "/api/admin/users") == 0 && strcmp(req.method, "GET") == 0) {
        if (!admin_token(&req)) { respond_json(s, 401, "Unauthorized", "{\"error\":\"请先登录管理员账号\"}"); return; }
        output_admin_users(s);
        return;
    }

    if (strcmp(req.path, "/api/admin/user/update") == 0 && strcmp(req.method, "POST") == 0) {
        char account[ACC_LEN] = {0}, name[NAME_LEN] = {0}, phone[PHONE_LEN] = {0}, id_no[IDNO_LEN] = {0};
        User *u;
        if (!admin_token(&req)) { respond_json(s, 401, "Unauthorized", "{\"error\":\"请先登录管理员账号\"}"); return; }
        if (!json_get_string(req.body, "account", account, sizeof account) || !(u = find_user(account))) {
            respond_json(s, 404, "Not Found", "{\"error\":\"用户不存在\"}");
            return;
        }
        if (!json_get_string(req.body, "name", name, sizeof name) ||
            !json_get_string(req.body, "phone", phone, sizeof phone)) {
            respond_json(s, 400, "Bad Request", "{\"error\":\"请填写用户名称和手机号\"}");
            return;
        }
        json_get_string(req.body, "idNo", id_no, sizeof id_no);
        if (!name[0] || strlen(name) > 20) {
            respond_json(s, 400, "Bad Request", "{\"error\":\"用户名称请控制在 1~20 个字符\"}");
            return;
        }
        if (phone[0] && (strlen(phone) < 6 || strlen(phone) > 15 || strspn(phone, "0123456789+- ") != strlen(phone))) {
            respond_json(s, 400, "Bad Request", "{\"error\":\"手机号格式不正确\"}");
            return;
        }
        if (id_no[0]) {
            size_t len = strlen(id_no), k;
            int ok = (len == 15 || len == 18);
            for (k = 0; ok && k < len; k++) {
                char ch = id_no[k];
                if (!isdigit((unsigned char)ch) && !(k == len - 1 && (ch == 'X' || ch == 'x'))) ok = 0;
            }
            if (!ok) {
                respond_json(s, 400, "Bad Request", "{\"error\":\"请输入正确的 15 位或 18 位居民身份证号码\"}");
                return;
            }
        }
        clean_field(name); clean_field(phone); clean_field(id_no);
        strncpy(u->name, name, NAME_LEN - 1); u->name[NAME_LEN - 1] = 0;
        strncpy(u->phone, phone, PHONE_LEN - 1); u->phone[PHONE_LEN - 1] = 0;
        strncpy(u->id_no, id_no, IDNO_LEN - 1); u->id_no[IDNO_LEN - 1] = 0;
        save_users();
        respond_json(s, 200, "OK", "{\"ok\":true}");
        return;
    }

    if (strcmp(req.path, "/api/admin/user/balance") == 0 && strcmp(req.method, "POST") == 0) {
        char account[ACC_LEN] = {0};
        int delta = 0;
        User *u;
        long long next;
        if (!admin_token(&req)) { respond_json(s, 401, "Unauthorized", "{\"error\":\"请先登录管理员账号\"}"); return; }
        if (!json_get_string(req.body, "account", account, sizeof account) || !(u = find_user(account))) {
            respond_json(s, 404, "Not Found", "{\"error\":\"用户不存在\"}");
            return;
        }
        if (!json_get_int(req.body, "deltaCents", &delta) || delta == 0) {
            respond_json(s, 400, "Bad Request", "{\"error\":\"请输入要调整的余额金额（正数增加，负数扣减）\"}");
            return;
        }
        if (delta > 1000000000 || delta < -1000000000) {
            respond_json(s, 400, "Bad Request", "{\"error\":\"单次调整金额不能超过 ¥10,000,000\"}");
            return;
        }
        next = u->balance + (long long)delta;
        if (next < 0) {
            respond_json(s, 400, "Bad Request", "{\"error\":\"扣减后余额不能小于 0\"}");
            return;
        }
        u->balance = next;
        save_users();
        {
            char out[256];
            snprintf(out, sizeof out, "{\"ok\":true,\"balanceCents\":%lld,\"balance\":%lld.%02lld}",
                u->balance, u->balance / 100, (u->balance % 100 + 100) % 100);
            respond_json(s, 200, "OK", out);
        }
        return;
    }

    if (strcmp(req.path, "/api/admin/recharges") == 0 && strcmp(req.method, "GET") == 0) {
        if (!admin_token(&req)) { respond_json(s, 401, "Unauthorized", "{\"error\":\"请先登录管理员账号\"}"); return; }
        output_admin_recharges(s);
        return;
    }

    if (strcmp(req.path, "/api/products") == 0 && strcmp(req.method, "GET") == 0) {
        static char out[16384];
        output_products(out, sizeof out);
        respond_json(s, 200, "OK", out);
        return;
    }

    if (strcmp(req.path, "/api/product") == 0 && strcmp(req.method, "GET") == 0) {
        const char *id = query_value(&req, "id");
        const Product *p = (id && *id) ? find_product(id) : NULL;
        if (!p) {
            respond_json(s, 404, "Not Found", "{\"error\":\"product not found\"}");
            return;
        }
        {
            char obj[1024];
            char out[1200];
            output_product_obj(p, obj, sizeof obj);
            snprintf(out, sizeof out, "{\"product\":%s}", obj);
            respond_json(s, 200, "OK", out);
        }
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
        u->balance = 10000; /* 新人礼金 ¥100.00 */
        gen_uid(u->uid, sizeof u->uid);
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

    if (strcmp(req.path, "/api/auth/logout") == 0 && strcmp(req.method, "POST") == 0) {
        revoke_token(req.auth);
        respond_json(s, 200, "OK", "{\"ok\":true}");
        return;
    }

    if (strcmp(req.path, "/api/auth/me") == 0 && strcmp(req.method, "GET") == 0) {
        Token *t = find_token(req.auth);
        if (!t) { respond_json(s, 401, "Unauthorized", "{\"error\":\"not logged in\"}"); return; }
        User *u = find_user(t->account);
        if (!u) { respond_json(s, 401, "Unauthorized", "{\"error\":\"not logged in\"}"); return; }
        char out[1024];
        char user_json[768];
        output_user(u, user_json, sizeof user_json);
        snprintf(out, sizeof out, "{\"user\":%s}", user_json);
        respond_json(s, 200, "OK", out);
        return;
    }

    if (strcmp(req.path, "/api/account/profile") == 0 && strcmp(req.method, "POST") == 0) {
        Token *t = find_token(req.auth);
        User *u;
        char name[NAME_LEN] = {0}, phone[PHONE_LEN] = {0}, id_no[IDNO_LEN] = {0};
        char out[1024], user_json[768];
        if (!t) { respond_json(s, 401, "Unauthorized", "{\"error\":\"请先登录\"}"); return; }
        u = find_user(t->account);
        if (!u) { respond_json(s, 401, "Unauthorized", "{\"error\":\"请先登录\"}"); return; }
        if (!json_get_string(req.body, "name", name, sizeof name) || !json_get_string(req.body, "phone", phone, sizeof phone)) {
            respond_json(s, 400, "Bad Request", "{\"error\":\"请填写用户名称和手机号\"}");
            return;
        }
        json_get_string(req.body, "idNo", id_no, sizeof id_no);
        if (!name[0] || strlen(name) > 20) {
            respond_json(s, 400, "Bad Request", "{\"error\":\"用户名称请控制在 1~20 个字符\"}");
            return;
        }
        if (phone[0] && (strlen(phone) < 6 || strlen(phone) > 15 || strspn(phone, "0123456789+- ") != strlen(phone))) {
            respond_json(s, 400, "Bad Request", "{\"error\":\"手机号格式不正确\"}");
            return;
        }
        if (id_no[0]) {
            size_t len = strlen(id_no), i;
            int ok = (len == 15 || len == 18);
            for (i = 0; ok && i < len; i++) {
                char ch = id_no[i];
                if (!isdigit((unsigned char)ch) && !(i == len - 1 && (ch == 'X' || ch == 'x'))) ok = 0;
            }
            if (!ok) {
                respond_json(s, 400, "Bad Request", "{\"error\":\"请输入正确的 15 位或 18 位居民身份证号码\"}");
                return;
            }
        }
        clean_field(name); clean_field(phone); clean_field(id_no);
        strncpy(u->name, name, NAME_LEN - 1); u->name[NAME_LEN - 1] = 0;
        strncpy(u->phone, phone, PHONE_LEN - 1); u->phone[PHONE_LEN - 1] = 0;
        strncpy(u->id_no, id_no, IDNO_LEN - 1); u->id_no[IDNO_LEN - 1] = 0;
        save_users();
        output_user(u, user_json, sizeof user_json);
        snprintf(out, sizeof out, "{\"user\":%s}", user_json);
        respond_json(s, 200, "OK", out);
        return;
    }

    if (strcmp(req.path, "/api/wallet/recharge") == 0 && strcmp(req.method, "POST") == 0) {
        respond_json(s, 400, "Bad Request", "{\"error\":\"充值已改为支付宝扫码支付，请刷新页面后重试\"}");
        return;
    }

    if (strcmp(req.path, "/api/wallet/recharge/qrcode") == 0 && strcmp(req.method, "POST") == 0) {
        Token *t = find_token(req.auth);
        User *u;
        int amount_cents = 0;
        Recharge *r;
        char qr[2048], err[512], qr_esc[4096], err_esc[1024], out[6400];
        int attempt, ok = 0;
        time_t now;
        struct tm *lt;
        if (!t) { respond_json(s, 401, "Unauthorized", "{\"error\":\"请先登录\"}"); return; }
        u = find_user(t->account);
        if (!u) { respond_json(s, 401, "Unauthorized", "{\"error\":\"请先登录\"}"); return; }
        if (!json_get_int(req.body, "amountCents", &amount_cents) || amount_cents <= 0 || amount_cents > 100000000) {
            respond_json(s, 400, "Bad Request", "{\"error\":\"请输入有效的金额（单笔 0.01 ~ 1,000,000 元）\"}");
            return;
        }
        if (g_recharge_count >= MAX_RECHARGES) {
            respond_json(s, 503, "Service Unavailable", "{\"error\":\"充值记录数量已达上限\"}");
            return;
        }
        r = &g_recharges[g_recharge_count];
        memset(r, 0, sizeof *r);
        strncpy(r->account, t->account, ACC_LEN - 1);
        r->amount_cents = amount_cents;
        r->paid = 0;
        now = time(NULL);
        lt = localtime(&now);
        strftime(r->created, sizeof r->created, "%Y-%m-%d %H:%M:%S", lt);
        for (attempt = 0; attempt < 4; attempt++) {
            if (attempt > 0) {
#ifdef _WIN32
                Sleep(300);
#else
                usleep(300000);
#endif
            }
            gen_recharge_id(r->id, sizeof r->id);
            err[0] = 0;
            if (alipay_precreate(r->id, r->amount_cents, "极客选品余额充值", qr, sizeof qr, err, sizeof err)) {
                ok = 1;
                break;
            }
            if (!alipay_error_retryable(err)) break;
        }
        if (!ok) {
            memset(r, 0, sizeof *r);
            json_escape(err, err_esc, sizeof err_esc);
            snprintf(out, sizeof out, "{\"error\":\"%s\"}", err_esc);
            respond_json(s, 502, "Bad Gateway", out);
            return;
        }
        g_recharge_count++;
        save_recharges();
        json_escape(qr, qr_esc, sizeof qr_esc);
        snprintf(out, sizeof out,
            "{\"ok\":true,\"recharge\":{\"id\":\"%s\",\"amountCents\":%d,\"qrCode\":\"%s\"}}",
            r->id, r->amount_cents, qr_esc);
        respond_json(s, 200, "OK", out);
        return;
    }

    if (strcmp(req.path, "/api/wallet/recharge/status") == 0 && strcmp(req.method, "GET") == 0) {
        Token *t = find_token(req.auth);
        const char *id_val = query_value(&req, "id");
        char id[RECHARGE_ID_LEN] = {0};
        Recharge *r = NULL;
        User *u;
        int i;
        char user_json[768], out[1024];
        if (!t) { respond_json(s, 401, "Unauthorized", "{\"error\":\"请先登录\"}"); return; }
        if (id_val) strncpy(id, id_val, sizeof id - 1);
        if (!id[0]) { respond_json(s, 400, "Bad Request", "{\"error\":\"参数错误\"}"); return; }
        for (i = 0; i < g_recharge_count; i++) {
            if (strcmp(g_recharges[i].account, t->account) == 0 && strcmp(g_recharges[i].id, id) == 0) {
                r = &g_recharges[i];
                break;
            }
        }
        if (!r) { respond_json(s, 404, "Not Found", "{\"error\":\"充值记录不存在\"}"); return; }
        u = find_user(t->account);
        if (!u) { respond_json(s, 401, "Unauthorized", "{\"error\":\"请先登录\"}"); return; }
        if (!r->paid) {
            int paid = 0;
            char trade_no[TRADE_NO_LEN] = {0}, err[512], err_esc[1024];
            if (!alipay_query_paid_retry(r->id, &paid, trade_no, sizeof trade_no, err, sizeof err)) {
                json_escape(err, err_esc, sizeof err_esc);
                snprintf(out, sizeof out, "{\"error\":\"%s\"}", err_esc);
                respond_json(s, 502, "Bad Gateway", out);
                return;
            }
            if (paid) {
                r->paid = 1;
                strncpy(r->trade_no, trade_no, TRADE_NO_LEN - 1);
                save_recharges();
                u->balance += r->amount_cents;
                save_users();
            }
        }
        if (r->paid) {
            output_user(u, user_json, sizeof user_json);
            snprintf(out, sizeof out, "{\"ok\":true,\"paid\":true,\"rechargeId\":\"%s\",\"user\":%s}", r->id, user_json);
        } else {
            snprintf(out, sizeof out, "{\"ok\":true,\"paid\":false,\"tradeStatus\":\"WAIT_BUYER_PAY\"}");
        }
        respond_json(s, 200, "OK", out);
        return;
    }

    if (strcmp(req.path, "/api/wallet/withdraw") == 0 && strcmp(req.method, "POST") == 0) {
        Token *t = find_token(req.auth);
        User *u;
        int amount_cents = 0;
        char out[1024], user_json[768];
        if (!t) { respond_json(s, 401, "Unauthorized", "{\"error\":\"请先登录\"}"); return; }
        u = find_user(t->account);
        if (!u) { respond_json(s, 401, "Unauthorized", "{\"error\":\"请先登录\"}"); return; }
        if (!json_get_int(req.body, "amountCents", &amount_cents) || amount_cents <= 0 || amount_cents > 100000000) {
            respond_json(s, 400, "Bad Request", "{\"error\":\"请输入有效的金额（单笔 0.01 ~ 1,000,000 元）\"}");
            return;
        }
        if (u->balance < (long long)amount_cents) {
            respond_json(s, 400, "Bad Request", "{\"error\":\"账户余额不足\"}");
            return;
        }
        u->balance -= amount_cents;
        save_users();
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

    if (strcmp(req.path, "/api/addresses") == 0) {
        Token *t = find_token(req.auth);
        if (!t) { respond_json(s, 401, "Unauthorized", "{\"error\":\"请先登录\"}"); return; }

        if (strcmp(req.method, "GET") == 0) {
            output_addresses(s, t->account);
            return;
        }
        if (strcmp(req.method, "POST") == 0) {
            char id[ADDR_ID_LEN] = {0}, name[NAME_LEN] = {0}, phone[PHONE_LEN] = {0};
            char region[REGION_LEN] = {0}, detail[DETAIL_LEN] = {0};
            int is_default = 0;
            Address *a = NULL;
            int has_id;
            if (!json_get_string(req.body, "name", name, sizeof name) ||
                !json_get_string(req.body, "phone", phone, sizeof phone) ||
                !json_get_string(req.body, "region", region, sizeof region) ||
                !json_get_string(req.body, "detail", detail, sizeof detail) ||
                !name[0] || strlen(phone) < 6 || !region[0] || !detail[0]) {
                respond_json(s, 400, "Bad Request", "{\"error\":\"请完整填写收货人、手机号、所在地区和详细地址\"}");
                return;
            }
            clean_field(name); clean_field(phone); clean_field(region); clean_field(detail);
            json_get_int(req.body, "isDefault", &is_default);
            has_id = json_get_string(req.body, "id", id, sizeof id);
            if (has_id && id[0]) {
                a = find_address(t->account, id);
                if (!a) { respond_json(s, 404, "Not Found", "{\"error\":\"收货地址不存在\"}"); return; }
            } else {
                a = NULL;
                if (count_addresses(t->account) >= 20) {
                    respond_json(s, 400, "Bad Request", "{\"error\":\"最多保存 20 个收货地址\"}");
                    return;
                }
            }
            if (!a) {
                int guard = 0;
                char new_id[ADDR_ID_LEN];
                if (g_addr_count >= MAX_ADDRS) {
                    respond_json(s, 503, "Service Unavailable", "{\"error\":\"地址数量已达上限\"}");
                    return;
                }
                do {
                    snprintf(new_id, sizeof new_id, "a%x%03x", (unsigned)time(NULL), (unsigned)(rand() & 0xfff));
                } while (find_address(t->account, new_id) && ++guard < 20);
                a = &g_addrs[g_addr_count++];
                memset(a, 0, sizeof *a);
                strncpy(a->account, t->account, ACC_LEN - 1);
                strncpy(a->id, new_id, ADDR_ID_LEN - 1);
                a->is_default = (is_default || count_addresses(t->account) == 1) ? 1 : 0;
            } else if (is_default) {
                a->is_default = 1;
            }
            strncpy(a->name, name, NAME_LEN - 1); a->name[NAME_LEN - 1] = 0;
            strncpy(a->phone, phone, PHONE_LEN - 1); a->phone[PHONE_LEN - 1] = 0;
            strncpy(a->region, region, REGION_LEN - 1); a->region[REGION_LEN - 1] = 0;
            strncpy(a->detail, detail, DETAIL_LEN - 1); a->detail[DETAIL_LEN - 1] = 0;
            if (a->is_default) {
                char keep_id[ADDR_ID_LEN];
                strncpy(keep_id, a->id, ADDR_ID_LEN - 1);
                keep_id[ADDR_ID_LEN - 1] = 0;
                set_default_address(t->account, keep_id);
            } else {
                save_addresses();
            }
            output_addresses(s, t->account);
            return;
        }
        if (strcmp(req.method, "DELETE") == 0) {
            const char *id = query_value(&req, "id");
            Address *a = find_address(t->account, id);
            int was_default;
            if (!a) { respond_json(s, 404, "Not Found", "{\"error\":\"收货地址不存在\"}"); return; }
            was_default = a->is_default;
            remove_address(a);
            if (was_default) ensure_default_address(t->account);
            output_addresses(s, t->account);
            return;
        }
    }

    if (strcmp(req.path, "/api/addresses/default") == 0 && strcmp(req.method, "POST") == 0) {
        Token *t = find_token(req.auth);
        char id[ADDR_ID_LEN] = {0};
        if (!t) { respond_json(s, 401, "Unauthorized", "{\"error\":\"请先登录\"}"); return; }
        if (!json_get_string(req.body, "id", id, sizeof id) || !find_address(t->account, id)) {
            respond_json(s, 404, "Not Found", "{\"error\":\"收货地址不存在\"}");
            return;
        }
        set_default_address(t->account, id);
        output_addresses(s, t->account);
        return;
    }

    if (strcmp(req.path, "/api/orders") == 0 && strcmp(req.method, "GET") == 0) {
        Token *t = find_token(req.auth);
        if (!t) { respond_json(s, 401, "Unauthorized", "{\"error\":\"请先登录\"}"); return; }
        output_orders(s, t->account);
        return;
    }

    if (strcmp(req.path, "/api/pay/qrcode") == 0 && strcmp(req.method, "POST") == 0) {
        Token *t = find_token(req.auth);
        char id[ORDER_ID_LEN] = {0};
        Order *o = NULL;
        int i;
        if (!t) { respond_json(s, 401, "Unauthorized", "{\"error\":\"请先登录\"}"); return; }
        if (!json_get_string(req.body, "id", id, sizeof id)) {
            respond_json(s, 400, "Bad Request", "{\"error\":\"参数错误\"}");
            return;
        }
        for (i = 0; i < g_order_count; i++) {
            if (strcmp(g_orders[i].account, t->account) == 0 && strcmp(g_orders[i].id, id) == 0) {
                o = &g_orders[i];
                break;
            }
        }
        if (!o) { respond_json(s, 404, "Not Found", "{\"error\":\"订单不存在\"}"); return; }
        if (strcmp(o->pay_method, "alipay") != 0) {
            respond_json(s, 400, "Bad Request", "{\"error\":\"该订单不是支付宝支付订单\"}");
            return;
        }
        if (strcmp(o->status, "pending") != 0 && strcmp(o->status, "shipped") != 0) {
            respond_json(s, 400, "Bad Request", "{\"error\":\"当前订单状态无需支付\"}");
            return;
        }
        if (o->paid) {
            char out[256];
            snprintf(out, sizeof out, "{\"ok\":true,\"paid\":true,\"orderId\":\"%s\"}", o->id);
            respond_json(s, 200, "OK", out);
            return;
        }
        {
            char qr[2048], err[512], qr_esc[4096], err_esc[1024], out[6400];
            int attempt, ok = 0;
            for (attempt = 0; attempt < 2; attempt++) {
                if (attempt > 0) {
#ifdef _WIN32
                    Sleep(300);
#else
                    usleep(300000);
#endif
                }
                err[0] = 0;
                if (alipay_precreate(o->id, o->total * 100, "极客选品订单", qr, sizeof qr, err, sizeof err)) {
                    ok = 1;
                    break;
                }
                if (!alipay_error_retryable(err)) break;
            }
            if (!ok) {
                json_escape(err, err_esc, sizeof err_esc);
                snprintf(out, sizeof out, "{\"error\":\"%s\"}", err_esc);
                respond_json(s, 502, "Bad Gateway", out);
                return;
            }
            json_escape(qr, qr_esc, sizeof qr_esc);
            snprintf(out, sizeof out,
                "{\"ok\":true,\"paid\":false,\"orderId\":\"%s\",\"total\":%d,\"qrCode\":\"%s\"}",
                o->id, o->total, qr_esc);
            respond_json(s, 200, "OK", out);
        }
        return;
    }

    if (strcmp(req.path, "/api/pay/status") == 0 && strcmp(req.method, "GET") == 0) {
        Token *t = find_token(req.auth);
        const char *id_val = query_value(&req, "id");
        char id[ORDER_ID_LEN] = {0};
        Order *o = NULL;
        int i;
        if (!t) { respond_json(s, 401, "Unauthorized", "{\"error\":\"请先登录\"}"); return; }
        if (id_val) strncpy(id, id_val, sizeof id - 1);
        if (!id[0]) { respond_json(s, 400, "Bad Request", "{\"error\":\"参数错误\"}"); return; }
        for (i = 0; i < g_order_count; i++) {
            if (strcmp(g_orders[i].account, t->account) == 0 && strcmp(g_orders[i].id, id) == 0) {
                o = &g_orders[i];
                break;
            }
        }
        if (!o) { respond_json(s, 404, "Not Found", "{\"error\":\"订单不存在\"}"); return; }
        if (strcmp(o->pay_method, "alipay") != 0) {
            respond_json(s, 400, "Bad Request", "{\"error\":\"该订单不是支付宝支付订单\"}");
            return;
        }
        if (o->paid) {
            char tn[160], out[512];
            json_escape(o->trade_no, tn, sizeof tn);
            snprintf(out, sizeof out, "{\"ok\":true,\"paid\":true,\"tradeNo\":\"%s\"}", tn);
            respond_json(s, 200, "OK", out);
            return;
        }
        {
            int paid = 0;
            char trade_no[TRADE_NO_LEN] = {0}, err[512], err_esc[1024], out[1024];
            if (!alipay_query_paid_retry(o->id, &paid, trade_no, sizeof trade_no, err, sizeof err)) {
                json_escape(err, err_esc, sizeof err_esc);
                snprintf(out, sizeof out, "{\"error\":\"%s\"}", err_esc);
                respond_json(s, 502, "Bad Gateway", out);
                return;
            }
            if (paid) {
                char tn[160];
                o->paid = 1;
                strncpy(o->trade_no, trade_no, TRADE_NO_LEN - 1);
                save_orders();
                json_escape(o->trade_no, tn, sizeof tn);
                snprintf(out, sizeof out, "{\"ok\":true,\"paid\":true,\"tradeNo\":\"%s\"}", tn);
            } else {
                snprintf(out, sizeof out, "{\"ok\":true,\"paid\":false,\"tradeStatus\":\"WAIT_BUYER_PAY\"}");
            }
            respond_json(s, 200, "OK", out);
        }
        return;
    }

    if (strcmp(req.path, "/api/orders/action") == 0 && strcmp(req.method, "POST") == 0) {
        Token *t = find_token(req.auth);
        char id[ORDER_ID_LEN] = {0}, action[16] = {0};
        Order *o = NULL;
        int i;
        if (!t) { respond_json(s, 401, "Unauthorized", "{\"error\":\"请先登录\"}"); return; }
        if (!json_get_string(req.body, "id", id, sizeof id) ||
            !json_get_string(req.body, "action", action, sizeof action)) {
            respond_json(s, 400, "Bad Request", "{\"error\":\"参数错误\"}");
            return;
        }
        for (i = 0; i < g_order_count; i++) {
            if (strcmp(g_orders[i].account, t->account) == 0 && strcmp(g_orders[i].id, id) == 0) {
                o = &g_orders[i];
                break;
            }
        }
        if (!o) { respond_json(s, 404, "Not Found", "{\"error\":\"订单不存在\"}"); return; }
        if (strcmp(action, "ship") == 0) {
            respond_json(s, 403, "Forbidden", "{\"error\":\"订单发货由商家在后台处理\"}");
            return;
        }
        if (strcmp(action, "receive") == 0 && strcmp(o->status, "shipped") == 0) {
            if (strcmp(o->pay_method, "alipay") == 0) {
                if (!o->paid) {
                    respond_json(s, 400, "Bad Request", "{\"error\":\"支付宝订单尚未支付\"}");
                    return;
                }
                /* 支付宝已支付，确认收货时不再从账户余额扣款 */
            } else {
                User *buyer = find_user(t->account);
                long long cost = (long long)o->total * 100;
                if (!buyer) { respond_json(s, 401, "Unauthorized", "{\"error\":\"请先登录\"}"); return; }
                if (buyer->balance < cost) {
                    char msg[256];
                    snprintf(msg, sizeof msg,
                        "{\"error\":\"账户余额不足，需支付 ¥%lld.%02lld，当前余额 ¥%lld.%02lld\"}",
                        cost / 100, cost % 100, buyer->balance / 100, buyer->balance % 100);
                    respond_json(s, 400, "Bad Request", msg);
                    return;
                }
                buyer->balance -= cost;
                save_users();
            }
            strcpy(o->status, "done");
        } else if (strcmp(action, "cancel") == 0 && strcmp(o->status, "pending") == 0) {
            if (strcmp(o->pay_method, "alipay") == 0 && o->paid) {
                respond_json(s, 400, "Bad Request", "{\"error\":\"订单已支付，暂不支持取消\"}");
                return;
            }
            strcpy(o->status, "cancelled");
            stock_adjust_items(o->items, +1);
        } else {
            respond_json(s, 400, "Bad Request", "{\"error\":\"当前订单状态不可执行该操作\"}");
            return;
        }
        save_orders();
        output_orders(s, t->account);
        return;
    }

    if (strcmp(req.path, "/api/checkout") == 0 && strcmp(req.method, "POST") == 0) {
        Token *t = find_token(req.auth);
        char address_id[ADDR_ID_LEN] = {0};
        char item_id[32] = {0};
        char items_buf[ITEMS_LEN] = {0};
        char pay_method[ORDER_PAY_LEN] = "balance";
        int qty = 0, direct = 0, total = 0, i;
        Address *addr;
        Cart *c;
        Order *o;
        time_t now;
        struct tm *lt;
        if (!t) { respond_json(s, 401, "Unauthorized", "{\"error\":\"请先登录\"}"); return; }
        if (!json_get_string(req.body, "addressId", address_id, sizeof address_id)) {
            respond_json(s, 400, "Bad Request", "{\"error\":\"请选择收货地址\"}");
            return;
        }
        if (json_get_string(req.body, "payMethod", pay_method, sizeof pay_method) &&
            strcmp(pay_method, "alipay") != 0) {
            strcpy(pay_method, "balance");
        }
        addr = find_address(t->account, address_id);
        if (!addr) { respond_json(s, 400, "Bad Request", "{\"error\":\"收货地址不存在，请重新选择\"}"); return; }

        direct = json_get_string(req.body, "itemId", item_id, sizeof item_id) && item_id[0];
        c = get_cart(t->account, 0);
        if (direct) {
            const Product *p = find_product(item_id);
            if (!p) { respond_json(s, 400, "Bad Request", "{\"error\":\"商品不存在\"}"); return; }
            if (!json_get_int(req.body, "qty", &qty) || qty <= 0) qty = 1;
            if (qty > 99) qty = 99;
            if (qty > p->stock) { respond_json(s, 400, "Bad Request", "{\"error\":\"库存不足\"}"); return; }
            snprintf(items_buf, sizeof items_buf, "%s:%d", p->id, qty);
        } else {
            const char *p;
            if (!c || !c->items[0]) {
                respond_json(s, 400, "Bad Request", "{\"error\":\"购物车是空的\"}");
                return;
            }
            p = c->items;
            while (*p) {
                char pid[32] = {0};
                int q = 0;
                const char *comma = strchr(p, ',');
                char seg[64];
                size_t seg_len = comma ? (size_t)(comma - p) : strlen(p);
                const Product *prod;
                if (seg_len >= sizeof seg) seg_len = sizeof seg - 1;
                memcpy(seg, p, seg_len); seg[seg_len] = 0;
                if (sscanf(seg, "%31[^:]:%d", pid, &q) == 2) {
                    prod = find_product(pid);
                    if (prod && q > prod->stock) {
                        char msg[256];
                        snprintf(msg, sizeof msg, "{\"error\":\"%s 库存不足（仅剩 %d 件）\"}", prod->name, prod->stock);
                        respond_json(s, 400, "Bad Request", msg);
                        return;
                    }
                }
                if (!comma) break;
                p = comma + 1;
            }
            strncpy(items_buf, c->items, sizeof items_buf - 1);
        }

        {
            const char *p = items_buf;
            while (*p) {
                char pid[32] = {0};
                int q = 0;
                const char *comma = strchr(p, ',');
                char seg[64];
                size_t seg_len = comma ? (size_t)(comma - p) : strlen(p);
                const Product *prod;
                if (seg_len >= sizeof seg) seg_len = sizeof seg - 1;
                memcpy(seg, p, seg_len); seg[seg_len] = 0;
                if (sscanf(seg, "%31[^:]:%d", pid, &q) == 2) {
                    prod = find_product(pid);
                    if (prod && q > 0) total += prod->price * q;
                }
                if (!comma) break;
                p = comma + 1;
            }
        }
        if (total <= 0) { respond_json(s, 400, "Bad Request", "{\"error\":\"订单金额异常\"}"); return; }
        if (g_order_count >= MAX_ORDERS) {
            respond_json(s, 503, "Service Unavailable", "{\"error\":\"订单数量已达上限\"}");
            return;
        }

        now = time(NULL);
        lt = localtime(&now);
        o = &g_orders[g_order_count];
        memset(o, 0, sizeof *o);
        gen_order_id(o->id, sizeof o->id);
        strftime(o->created, sizeof o->created, "%Y-%m-%d %H:%M:%S", lt);
        strncpy(o->account, t->account, ACC_LEN - 1);
        strncpy(o->items, items_buf, ITEMS_LEN - 1);
        o->total = total;
        strcpy(o->status, "pending");
        strncpy(o->addr_name, addr->name, NAME_LEN - 1);
        strncpy(o->addr_phone, addr->phone, PHONE_LEN - 1);
        strncpy(o->addr_region, addr->region, REGION_LEN - 1);
        strncpy(o->addr_detail, addr->detail, DETAIL_LEN - 1);
        strncpy(o->pay_method, pay_method, ORDER_PAY_LEN - 1);
        o->paid = 0;
        o->trade_no[0] = 0;
        g_order_count++;
        if (!stock_adjust_items(o->items, -1)) {
            g_order_count--;
            memset(o, 0, sizeof *o);
            respond_json(s, 400, "Bad Request", "{\"error\":\"库存不足，请刷新商品后重试\"}");
            return;
        }

        if (strcmp(o->pay_method, "alipay") == 0) {
            char qr[2048], err[512], qr_esc[4096], err_esc[1024];
            char obj[4096], out[6400];
            int attempt, ok = 0;
            /* 支付宝 precreate 偶发 aop.ACQ.SYSTEM_ERROR；按官方建议换新单号自动重试 */
            for (attempt = 0; attempt < 4; attempt++) {
                if (attempt > 0) {
                    gen_order_id(o->id, sizeof o->id);
#ifdef _WIN32
                    Sleep(300);
#else
                    usleep(300000);
#endif
                }
                err[0] = 0;
                if (alipay_precreate(o->id, o->total * 100, "极客选品订单", qr, sizeof qr, err, sizeof err)) {
                    ok = 1;
                    break;
                }
                if (!alipay_error_retryable(err)) break;
            }
            if (!ok) {
                stock_adjust_items(o->items, +1);
                g_order_count--;
                memset(o, 0, sizeof *o);
                json_escape(err, err_esc, sizeof err_esc);
                snprintf(out, sizeof out, "{\"error\":\"%s\"}", err_esc);
                respond_json(s, 502, "Bad Gateway", out);
                return;
            }
            save_orders();
            if (!direct && c) {
                c->items[0] = 0;
                save_carts();
            }
            output_order_obj(o, obj, sizeof obj);
            json_escape(qr, qr_esc, sizeof qr_esc);
            snprintf(out, sizeof out, "{\"ok\":true,\"order\":%s,\"pay\":{\"qrCode\":\"%s\"}}", obj, qr_esc);
            respond_json(s, 200, "OK", out);
            return;
        }

        save_orders();

        if (!direct && c) {
            c->items[0] = 0;
            save_carts();
        }
        {
            char obj[4096];
            char out[4600];
            output_order_obj(o, obj, sizeof obj);
            snprintf(out, sizeof out, "{\"ok\":true,\"order\":%s}", obj);
            respond_json(s, 200, "OK", out);
        }
        return;
    }

    if (strcmp(req.method, "GET") == 0 && strncmp(req.path, "/api/", 5) != 0) {
        if (serve_static_file(s, req.path)) return;
    }

    respond_json(s, 404, "Not Found", "{\"error\":\"not found\"}");
}

/* ------------------------------ main ------------------------------ */

int main(int argc, char **argv) {
    const char *host = "0.0.0.0";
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
    load_admin();
    load_products();
    load_tokens();
    load_carts();
    load_addresses();
    load_orders();
    load_recharges();
    if (g_addr_count == 0 && find_user("demo")) {
        Address *a = &g_addrs[g_addr_count++];
        memset(a, 0, sizeof *a);
        strcpy(a->account, "demo");
        strcpy(a->id, "a-demo-001");
        strcpy(a->name, "体验用户");
        strcpy(a->phone, "13800000000");
        strcpy(a->region, "广东省深圳市南山区");
        strcpy(a->detail, "科技园南路 88 号 3 栋 501");
        a->is_default = 1;
        save_addresses();
    }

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
    printf("Allowed frontend origin: https://haole257.github.io/e_commerce_website-src/\n");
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
