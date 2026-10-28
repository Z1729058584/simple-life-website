# 杜宾犬 2.19.14 候选素材

这套杜宾犬是同一角色的幼年、青年、成年三个阶段。每阶段包含八个独立方位、四帧侧向走路，以及待机、吃饭、睡觉、招呼四个动作，共 48 张 256×256 透明 PNG。阶段随桌宠现有成长进度变化，不另建一份成长存档。

## 角色身份基准

- 黑色短毛，固定棕褐色眉点、口鼻、胸部和四肢斑纹；左胸小水滴状棕斑。
- 深琥珀色眼睛，左耳尖略向前折，自然长尾，无项圈。
- 成长只改变体型、头身比与肌肉感；所有阶段保持上述特征。

`puppy-turnaround-walk-concept.png`、`adolescent-turnaround-walk-concept.png`、`adult-turnaround-walk-concept.png` 是方位与步态原图；`sources/*-actions.png` 是对应年龄的动作原图。运行 `build_sprites.py` 再运行 `refine_walk.py` 可重建候选帧及审阅图。`sprites/{Puppy,Junior,Adult}/contact.png` 是最终逐帧接触表，`walk-comparison.png` 展示后腿修正。

## 验收状态

源图和候选帧已逐张审阅同一个体的脸、耳、尾和斑纹；走路修正仅作用于下半身，顶部身份像素不变。客户端隔离测试通过 157 项，候选 DLL 中的 48 张杜宾犬帧与审阅帧逐字节相同。2.19.14 仍需在实际桌宠窗口中检查切换、移动和成长效果，故当前是**本机候选**，未公开发布。

`apply_client_21914.py` 仅用于维护源码；受影响的原源码文件保存在忽略提交的 `source-backup-21914/`。本目录的 `publish-21914/` 与 `package-21914/` 也是本机产物，不包含用户账号和数据。
