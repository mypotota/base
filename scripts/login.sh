#!/usr/bin/env bash
#
# base 知识库登录脚本（macOS + Linux 通用，兼容 bash 3.2）
#
# 通过 GitHub 设备码流程（Device Flow）完成浏览器授权：
#   终端显示一次性代码 → 浏览器打开 github.com/login/device 输入代码并授权
#   → 之后 git fetch / push 认证全部自动，无需再输入账号密码或令牌
#
# 优先使用 GitHub CLI（gh）授权；未安装 gh 时自动改用内置设备码流程（仅依赖 curl）。
#
# 用法:
#   ./login.sh            正常登录（推送认证已可用则直接跳过）
#   ./login.sh --check    只检查登录状态，不做任何修改
#   ./login.sh --no-gh    跳过 gh，强制使用内置设备码流程
#
set -u

NO_GH=0
CHECK_ONLY=0
for arg in "$@"; do
  case "$arg" in
    --check)   CHECK_ONLY=1 ;;
    --no-gh)   NO_GH=1 ;;
    -h|--help) sed -n '2,12p' "$0" | sed 's/^# \{0,1\}//'; exit 0 ;;
    *) echo "用法: $0 [--check|--no-gh]"; exit 1 ;;
  esac
done

REPO_DIR="$(cd "$(dirname "$0")/.." && pwd)"

# GitHub CLI 的公开 OAuth 应用 ID（内置设备码流程借用它，
# 浏览器授权页面会显示应用名为 GitHub CLI）
CLIENT_ID="178c6fc778ccc68e1d6a"
DEVICE_ENDPOINT="https://github.com/login/device/code"
TOKEN_ENDPOINT="https://github.com/login/oauth/access_token"
API_USER="https://api.github.com/user"

# ---------------------------------------------------------------- 小工具 --
die() { echo "错误: $1" >&2; exit 1; }

step() { echo; echo "==> $1"; }

# 取 JSON 字段（响应为单行紧凑 JSON，够用且不依赖 jq）
json_str() { sed -n "s/.*\"$1\":\"\\([^\"]*\\)\".*/\\1/p"; }
json_num() { sed -n "s/.*\"$1\":\\([0-9][0-9]*\\).*/\\1/p"; }

# 推送认证是否可用：--dry-run 会真实走一遍鉴权协商但不推送任何东西；
# 对公开仓库 fetch/ls-remote 匿名也能成功，所以必须用 push 来检验
push_auth_ok() {
  local branch
  branch="$(git rev-parse --abbrev-ref HEAD 2>/dev/null)" || return 1
  GIT_TERMINAL_PROMPT=0 git push --dry-run origin "HEAD:$branch" >/dev/null 2>&1
}

# github.com 是否可达（8 秒内快速失败，避免网络黑洞时干等 git 的长超时；
# 已设置 https_proxy 环境变量时 curl 会自动使用）
github_reachable() {
  curl -sS -m 8 -o /dev/null https://github.com 2>/dev/null
}

# 挂接 gh 作为 github.com 的全局凭证助手（写入绝对路径，定时任务中也能找到）
helper_use_gh() {
  git config --global --unset-all credential.https://github.com.helper >/dev/null 2>&1
  git config --global credential.https://github.com.helper "!$(command -v gh) auth git-credential"
}

# ---------------------------------------------------------------- 检查 --
do_check() {
  if ! github_reachable; then
    echo "✗ 无法连接 github.com（网络不通或需代理），登录状态未知"
    echo "  需要代理时可先: export https_proxy=http://127.0.0.1:端口"
    return 1
  fi
  if push_auth_ok; then
    echo "✓ 推送认证可用，无需登录"
    command -v gh >/dev/null 2>&1 && gh auth status 2>&1 | sed 's/^/    /'
    return 0
  fi
  echo "✗ 推送认证不可用"
  if command -v gh >/dev/null 2>&1; then
    echo "  - gh 已安装，当前状态:"
    gh auth status 2>&1 | sed 's/^/    /' || true
  else
    echo "  - 未安装 gh（可选，脚本无 gh 也能登录）"
  fi
  echo "  - 运行 $REPO_DIR/scripts/login.sh 通过浏览器设备码授权"
  return 1
}

# ---------------------------------------------------- 路径一：gh 授权 --
gh_flow() {
  # gh 里已有令牌：只需（重新）挂接凭证助手
  if [ -n "$(gh auth token --hostname github.com 2>/dev/null)" ]; then
    step "检测到 gh 已持有令牌，重新挂接 git 凭证助手"
    helper_use_gh
    return 0
  fi
  step "启动 gh 浏览器授权（终端会显示一次性代码，按回车打开浏览器）"
  gh auth login --hostname github.com --git-protocol https --skip-ssh-key --web || return 1
  helper_use_gh
}

# ------------------------------------------------ 路径二：内置设备码流程 --
builtin_flow() {
  step "向 GitHub 申请设备码"
  local resp
  resp="$(curl -sS -m 20 -X POST "$DEVICE_ENDPOINT" \
            -H "Accept: application/json" \
            --data-urlencode "client_id=$CLIENT_ID" \
            --data-urlencode "scope=repo")" || \
    die "无法连接 github.com，请检查网络（需要代理时可先 export https_proxy=... 后重试）"

  local user_code uri device_code interval expires_in
  user_code="$(printf '%s' "$resp" | json_str user_code)"
  uri="$(printf '%s' "$resp"     | json_str verification_uri)"
  device_code="$(printf '%s' "$resp" | json_str device_code)"
  interval="$(printf '%s' "$resp"  | json_num interval)"
  expires_in="$(printf '%s' "$resp" | json_num expires_in)"
  [ -n "$user_code" ] && [ -n "$device_code" ] || die "GitHub 返回异常: $resp"
  : "${uri:=https://github.com/login/device}"
  : "${interval:=5}"
  : "${expires_in:=900}"

  echo
  echo "=============================================================="
  echo "  ① 在浏览器打开:  $uri"
  echo "  ② 登录 GitHub 后输入一次性代码:"
  echo
  echo "        $user_code"
  echo
  echo "  （代码 $((expires_in / 60)) 分钟内有效，授权后这里会自动继续）"
  echo "=============================================================="
  # 尽力自动打开浏览器，打不开也不影响手动操作
  ( xdg-open "$uri" >/dev/null 2>&1 || open "$uri" >/dev/null 2>&1 ) &
  trap 'echo; echo "已取消"; exit 130' INT TERM

  step "等待浏览器完成授权..."
  local deadline token err
  deadline=$(( $(date +%s) + expires_in ))
  token=""
  while [ "$(date +%s)" -lt "$deadline" ]; do
    sleep "$interval"
    resp="$(curl -sS -m 20 -X POST "$TOKEN_ENDPOINT" \
              -H "Accept: application/json" \
              --data-urlencode "client_id=$CLIENT_ID" \
              --data-urlencode "device_code=$device_code" \
              --data-urlencode "grant_type=urn:ietf:params:oauth:grant-type:device_code" 2>/dev/null)" || continue
    err="$(printf '%s' "$resp" | json_str error)"
    case "$err" in
      "")                 token="$(printf '%s' "$resp" | json_str access_token)"; break ;;
      authorization_pending) ;;
      slow_down)          interval=$((interval + 5)) ;;
      expired_token)      die "设备码已过期，请重新运行 ./scripts/login.sh" ;;
      access_denied)      die "授权已在浏览器中被取消" ;;
      *)                  die "授权失败: $err" ;;
    esac
  done
  [ -n "$token" ] || die "等待授权超时，请重新运行 ./scripts/login.sh"
  trap - INT TERM

  step "获取账号信息并保存凭证"
  local login
  login="$(curl -sS -m 20 -H "Authorization: token $token" "$API_USER" 2>/dev/null \
             | tr ',' '\n' | sed -n 's/^ *"login": *"\([^"]*\)".*/\1/p' | head -1)"
  : "${login:=x-access-token}"

  git config --global --unset-all credential.https://github.com.helper >/dev/null 2>&1
  git config --global credential.https://github.com.helper store
  printf 'protocol=https\nhost=github.com\nusername=%s\npassword=%s\n' "$login" "$token" \
    | git credential-store store
  chmod 600 "$HOME/.git-credentials" 2>/dev/null
  echo "已保存令牌（账号 $login，明文存放于 ~/.git-credentials，权限 600）"
}

# ---------------------------------------------------------------- 主流程 --
main() {
  cd "$REPO_DIR" || exit 1
  git rev-parse --is-inside-work-tree >/dev/null 2>&1 || die "$REPO_DIR 不是 git 仓库"

  local url
  url="$(git remote get-url origin 2>/dev/null)" || die "未配置 origin 远程仓库"
  case "$url" in
    https://github.com/*) ;;
    git@github.com:*) echo "远程已是 SSH 方式（$url），无需 HTTPS 登录"; exit 0 ;;
    *) die "远程 $url 非 github.com HTTPS，本脚本暂不支持" ;;
  esac

  if [ "$CHECK_ONLY" -eq 1 ]; then
    do_check
    exit $?
  fi

  # 登录必须能连上 github.com，先快速失败并给出代理提示
  if ! github_reachable; then
    die "无法连接 github.com，请检查网络（需要代理时可先 export https_proxy=http://127.0.0.1:端口 再运行）"
  fi

  if push_auth_ok; then
    echo "✓ 推送认证已可用，无需登录（检查状态可用 --check）"
    exit 0
  fi

  # 未安装 gh 时：终端里询问是否自动安装，非交互场景直接走内置流程
  if [ "$NO_GH" -eq 0 ] && ! command -v gh >/dev/null 2>&1; then
    local install_cmd=""
    if command -v apt-get >/dev/null 2>&1; then install_cmd="sudo apt-get install -y gh"
    elif command -v brew   >/dev/null 2>&1; then install_cmd="brew install gh"
    elif command -v dnf    >/dev/null 2>&1; then install_cmd="sudo dnf install -y gh"
    elif command -v pacman >/dev/null 2>&1; then install_cmd="sudo pacman -S --noconfirm gh"
    elif command -v zypper >/dev/null 2>&1; then install_cmd="sudo zypper install -y gh"
    fi
    echo "==> 未检测到 GitHub CLI (gh)"
    if [ -n "$install_cmd" ] && [ -t 0 ]; then
      printf "    是否现在执行 [%s] ? [y/N] " "$install_cmd"
      local ans; read -r ans
      case "$ans" in
        y|Y|yes|YES) $install_cmd ;;
      esac
    fi
    command -v gh >/dev/null 2>&1 || {
      echo "==> 改用内置设备码流程（无需 gh，仅依赖 curl）"
      NO_GH=1
    }
  fi

  if [ "$NO_GH" -eq 0 ] && command -v gh >/dev/null 2>&1; then
    gh_flow || die "gh 授权未完成（也可用 --no-gh 走内置设备码流程）"
  else
    builtin_flow
  fi

  step "验证推送认证"
  if push_auth_ok; then
    echo "✓ 登录成功，fetch / push 认证已全部自动"
    echo "  提示: 如需提交计入 GitHub 贡献图，可将 user.email 设为 GitHub 邮箱"
  else
    die "凭证已保存但验证未通过，请检查网络后运行 $REPO_DIR/scripts/login.sh --check"
  fi
}

main
