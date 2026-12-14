# Languages (语言)

[EN/English](https://lyuwenhan.github.io/extensions/minecraft-java/seedgen/README/README.html)|[ZH-CN/简体中文](https://lyuwenhan.github.io/extensions/minecraft-java/seedgen/README/README_ZH-CN.html)

# Seedgen (种子生成)

一个客户端 Fabric 模组, 根据已知世界种子在客户端本地生成原版地形, 无需服务器加载或生成每一个来源区块。

支持的模组：[Voxy](https://modrinth.com/mod/voxy)、[Xaero's World Map](https://modrinth.com/mod/xaeros-world-map)、[JourneyMap](https://modrinth.com/plugin/journeymap)。

> [!IMPORTANT]
> 多人服务器生成必须使用完全正确的世界种子。错误的种子会产生与服务器不一致的地形。受 [MC-55596](https://bugs.mojang.com/browse/MC/issues/MC-55596) 影响, 即使种子正确, 树木等生成地物也有可能与服务器不一致。

## 命令

省略可选参数可查询当前值。

| 命令 | 说明 |
| --- | --- |
| `/seedgen status` | 查看当前世界的生成状态。 |
| `/seedgen enable [true\|false\|toggle]` | 控制当前服务器或单人存档的生成开关。 |
| `/seedgen isolation [true\|false\|toggle]` | 控制当前多人服务器的种子隔离。 |
| `/seedgen allowmismatchedseed [true\|false\|toggle]` | 全局允许使用与服务器哈希不匹配的种子生成，默认关闭。 |
| `/seedgen seed [seed]` | 查看当前种子，或设置多人种子。支持数字和文本种子。 |
| `/seedgen seed unset` | 清除服务器保存的种子。开启隔离时也清除当前哈希的种子，保留其他生成选项和其他哈希记录。 |
| `/seedgen world info` | 查看当前世界生成设置。 |
| `/seedgen world type [type]` | 查看世界预设，或设置多人世界预设。省略参数或在命令末尾输入空格后按 Tab，可查看支持的类型。 |
| `/seedgen world structures [true\|false\|toggle]` | 查看结构生成开关，或修改多人设置。 |
| `/seedgen world generator` | 查看当前生成器 JSON。 |
| `/seedgen world generator set <json>` | 将 JSON 对象保存为紧凑字符串。 |
| `/seedgen world generator reset` | 将生成器设置恢复为 `{}`。 |
| `/seedgen world reset` | 恢复全部世界生成默认值并清除种子。 |
| `/seedgen radius [value]` | 控制生成半径，单位为区块。默认 `64`，最小 `1`。 |
| `/seedgen threads [value]` | 设置 `1` 至 `256` 个工作线程，默认 `32`。 |
| `/seedgen progress [true\|false\|toggle]` | 控制进度 BossBar，默认关闭。 |
| `/seedgen generateforfreecam [true\|false\|toggle]` | 控制摄像机附近的生成，默认关闭。 |
| `/seedgen generateforworldmapcenter [true\|false\|toggle]` | 控制打开的 Xaero 或 JourneyMap 全屏地图中心附近的生成，默认关闭。 |

全局选项 `allowMismatchedSeed` 默认为 `false`。种子不匹配时会禁止生成，并显示红色错误和处理方法。开启后会显示黄色警告并建议更换种子，生成可以继续。启用种子隔离时，当前哈希仍须配置种子。

## 支持版本

- Minecraft 26.3
- Fabric Loader 0.19.5+
- Fabric API 0.160.5+
- Java 25
- Voxy (可选)
- Xaero's World Map (可选)
- JourneyMap (可选)

## License

MIT
