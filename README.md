# 5AP3 26.3 Fabric

Vape 4.21 产品层改写为 **Minecraft 26.3 + Fabric API** 原生客户端模组。

产品层业务逻辑（模块、HUD、配置、事件体系、渲染管线）保留原有实现，原来的 Java agent / Javassist 注入 / JNI 桥接替换为 Fabric Mixin 入口，因此不需要 instrumentation agent，直接放进 `mods/` 即可加载。

## 环境要求

| 项 | 版本 |
|---|---|
| Minecraft | 26.3 |
| Fabric Loader | >= 0.20.1 |
| Fabric API | 0.169.0+26.3 |
| Java | 25 |

## 构建

```bash
./gradlew build
```

产物：`build/libs/vapeinall-4.21-26.3-fabric.jar`，复制到实例的 `mods/` 目录。

## 场景测试

项目内置 Gradle 场景任务，会启动真实客户端、进入超平坦世界并驱动产品层 API：

```bash
./gradlew runScenario
```

报告写入 `scenario-output/scenario-report.json`，包含事件计数、功能行为断言与截图证据。

## 结构

```
src/main/java/gg/vape/
├── fabric/        Fabric 入口、Mixin、场景测试框架
├── event/         事件定义与派发
├── module/        功能模块（战斗 / 移动 / 渲染 / 世界 / 杂项）
├── mapping/       跨版本映射与包装层
├── wrapper/       Minecraft 对象包装
├── rotation/      视角与旋转控制
└── ui/            ClickGUI 与 HUD
```

## 26.3 适配说明

原产品层通过字节码注入挂载事件，26.3 上改由 Fabric Mixin 直接派发。主要差异点：

- 输入后端由 GLFW 迁移到 SDL，按键通过 SDL scancode 映射到产品层虚拟键，键名使用 `InputConstants.Type.KEYBOARD`。
- 一帧拆分为 `extract → render`，渲染相关事件在 `GameRenderer.extract` / `renderLevel` 派发。
- GPU 缓冲区类型迁移到 RenderPearl，世界投影矩阵从 `CameraRenderState.projectionMatrix` 获取。
- 第一人称手部渲染使用 `FirstPersonHandsAndItemsRenderer` 与对应渲染状态。
- 雾效使用 `FogData`，Clear Water 改写 `environmentalStart/End`。
- 世界时间通过 `ClientClockManager.getInstance(...).totalTicks()` 读取。
- 聊天消息接口使用 `GuiMessageSource`，实体渲染使用 `EntityRenderState`。

部分旧版本专属功能（Chams、ESP Outline/Skeleton、1.8.9 Blockhit 等）在 26.3 上按产品层原有版本约束不注册，属于既有设计而非移植缺失。

## 许可

GPL-3.0，见 `LICENSE`。
