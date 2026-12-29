# BladeIcons 1.20.1（Forge）移植版

把拔刀剑的每把刀离屏烘焙成 128×128 缓存图标，在创造栏 / JEI 等界面用 2D 图标替代 3D 模型渲染，解决"刀一多 JEI 就卡"。
基于 1.12.2 原版（作者 MFn233）逻辑重写，渲染层迁移到 1.20.1 API。

## ⚠️ 状态：未经编译/实测

本工程未在 1.20.1 Forge 环境编译和运行过（开发环境无法拉取 Minecraft 依赖）。
请在装了 Forge 1.20.1 开发环境的机器上执行：

    gradlew build        # 产物：build/libs/BladeIcons-1.0.0.jar

如编译报错，多数是 1.20.1 API 签名差异，按报错行对照原版类修改即可（重点：BladeIconBaker.bake）。

## 与原版的关键差异

| 项 | 1.12.2 原版 | 本移植版 |
|---|---|---|
| 拦截方式 | Item 的 TEISR 包装器 | Mixin 注入原版 `ItemRenderer.renderGuiItem` HEAD |
| 渲染状态 | GlStateManager | RenderSystem |
| 离屏缓冲 | Framebuffer | RenderTarget |
| GUI 绘制 | 手写 BufferBuilder | GuiGraphics.blit |
| NBT | hasTagCompound/getString | hasTag/getString（Tag 元素） |

注入点选在原版类，不碰重锋内部，理论上不会因为重锋更新而崩（rough_blade 崩在注入拔刀剑自身类）。

## 安装

把 jar 放进 mods 文件夹（客户端）。无需前置。配置文件：`config/bladeicons-client.toml`。

## 命令（客户端）

| 命令 | 作用 |
|---|---|
| `/bladeicons status` | 查看计数、缓存目录 |
| `/bladeicons auto on\|off` | 总开关 |
| `/bladeicons build` | 把背包里的刀入队烘焙 |
| `/bladeicons build all` | 扫描全部物品注册表入队（量大） |
| `/bladeicons tune scale\|offx\|offy <值>` | 图标大小/偏移微调 |
| `/bladeicons dump` | 输出手持刀的 key/签名（排查图标串刀） |
| `/bladeicons clear` | 清空缓存（config/mfn_bladeicons/icons） |

## 配置要点

- `policy`：`CREATIVE_AND_JEI`（默认）/ `CREATIVE_ONLY` / `ALL_GUI`
- `size`：128 默认；模糊可调 256 后 `/bladeicons clear` 再 `build`
- `bakeDelayMs` 8000 / `verifyDelayMs` 12000：等模型贴图加载完再拍，避免空心菱形
- `blacklist`：注册名含这些词的不处理；不要加 wrapper

## 已知风险（实测时重点看）

1. **图标全透明/黑块**：bake() 的投影矩阵、RenderTarget 绑定问题。可尝试在 renderGuiItem 前后
   加 `RenderSystem.setProjectionMatrix(new Matrix4f().setOrtho(0, 24, 24, 0, -3000, 3000), VertexSorting.ORTHOGRAPHIC_Z)`。
   注意 1.20.1 GUI 的 z 通常在 0~1000（与 1.12.2 的 -2000 不同），可能需要去掉 translate(0,0,-2000)。
2. **生存物品栏里的刀也变图标**：默认走原版 renderGuiItem，所有 GUI 都会替换；需要按 screen 类细分可在 RenderPolicy 加判断。
3. **叠加层（耐久条等）**：原版 renderGuiItem 不含装饰层，图标上一般没有耐久条；若想要可用 skipDamaged 让受损刀回退 3D。
4. 与"加速渲染 / 迟来的礼物"是否共存需实测；出问题先用 `/bladeicons auto off` 关闭。
