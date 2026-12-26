# mod-minecolonies-map-placer

MineColonies / Structurize の建物を、俯瞰マップ（真上の図と横の断面）を見ながら配置する、NeoForge 1.21.1 のクライアント mod。

## 設計メモ
- 配置の確定は、Structurize の `BuildToolPlacementMessage`（種別、handlerId、パック ID、ブループリントのパス、位置、向きと反転）をサーバーに送るだけで足りる。
- 位置は、真上の図で X と Z、横の断面で Y を決める（横は建物の中心を通る面での地形の断面）。
- 段階1（今）: M キーで、プレイヤーの周囲 ±96 ブロックの真上の図を出し、クリックした場所の座標と地表の高さを表示する。
- 段階2: 横の断面の図。
- 段階3: Structurize のブループリントの外形を重ねて、回転・反転する。
- 段階4: `BuildToolPlacementMessage` を送って配置する。

## ビルド
`./gradlew build`。段階3以降で、Structurize などの jar を `libs/` に置く。

## ライセンス

この mod のコードは MIT ライセンスです（LICENSE を参照）。ただし、実行時に必要な MineColonies（GPLv3）、LittleMaidModelLoader（非営利のみ）、Mekanism などの mod には、それぞれのライセンスが別にあります。
