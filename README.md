# OpenFGA Servlet Application

TomcatとOpenFGA Java SDKを使用した認可サンプルアプリケーション

このプロジェクトは、OpenFGAの複雑な認可モデルでの大規模パフォーマンステストを目的としています。

## プロジェクト概要

- **目的**: 複雑な認可モデル（10タイプ、35リレーション）での大規模パフォーマンステスト
- **テスト規模**: 10万タプル作成後、さらに2万タプル追加時のパフォーマンス測定
- **開発日**: 2025年12月13日〜14日

## 開発環境

- **Java**: JDK 17.0.3.1 (`C:\Program Files\Java\jdk-17.0.3.1`)
- **Maven**: Apache Maven 3.9.6 (`C:\dev\apache-maven-3.9.6`)
- **Tomcat**: Apache Tomcat 10.1.20 (`c:\dev\apache-tomcat-10.1.20`)
- **OpenFGA**: Dockerコンテナで実行 (http://localhost:8080)
- **Tomcat稼働ポート**: 8888（デフォルトの8080から変更）

## プロジェクト構成

```
openfga_java/
├── pom.xml
├── .env.example          # 環境変数のサンプル
├── .gitignore
├── src/
│   └── main/
│       ├── java/
│       │   └── com/
│       │       └── example/
│       │           └── openfga/
│       │               ├── OpenFgaClientManager.java
│       │               └── servlet/
│       │                   ├── CreateStoreServlet.java
│       │                   ├── WriteModelServlet.java
│       │                   ├── CreateTupleServlet.java
│       │                   ├── BulkCreateServlet.java
│       │                   ├── CheckPermissionServlet.java
│       │                   ├── ComplexModelServlet.java
│       │                   └── BulkCreateComplexServlet.java
│       └── webapp/
│           ├── WEB-INF/
│           │   └── web.xml
│           └── index.html
└── README.md
```

## 設定

### 環境変数の設定

OpenFGAの接続先は環境変数で設定できます。

#### 方法1: .envファイルを使用（推奨）

1. `.env.example`をコピーして`.env`ファイルを作成:

```powershell
Copy-Item .env.example .env
```

2. `.env`ファイルを編集:

```bash
# OpenFGA Configuration
OPENFGA_API_URL=http://localhost:8080
OPENFGA_STORE_ID=01KCB4Y0D4QHNP11KQPDX35ZE3
```

#### 方法2: システム環境変数を使用

```powershell
# PowerShellで環境変数を設定
$env:OPENFGA_API_URL = "http://localhost:8080"
$env:OPENFGA_STORE_ID = "01KCB4Y0D4QHNP11KQPDX35ZE3"
```

#### 方法3: Tomcat起動時に設定

Tomcatの起動スクリプトで環境変数を設定:

```powershell
$env:OPENFGA_API_URL = "http://your-openfga-server:8080"
$env:OPENFGA_STORE_ID = "your-store-id"
$env:JAVA_HOME = "C:\Program Files\Java\jdk-17.0.3.1"
$env:CATALINA_HOME = "c:\dev\apache-tomcat-10.1.20"
& "c:\dev\apache-tomcat-10.1.20\bin\catalina.bat" start
```

**注意**: `.env`ファイルは`.gitignore`に含まれており、Gitにコミットされません。

## 実装したサーブレット

### 基本操作

1. **OpenFgaClientManager**
   - OpenFGAクライアントのシングルトン管理
   - ストアIDごとのクライアントインスタンス生成

2. **CreateStoreServlet** (`/api/store`)
   - 新しいストアの作成
   - POST リクエストでストア名を指定

3. **WriteModelServlet** (`/api/model`)
   - 認可モデルの定義
   - ドキュメント型のシンプルなモデル（owner, editor, viewer）

4. **CreateTupleServlet** (`/api/tuple`)
   - 単一タプルの作成
   - リレーションシップの定義

5. **CheckPermissionServlet** (`/api/check`)
   - 権限チェックの実行
   - GET パラメータ: user, relation, object

### パフォーマンステスト用

6. **BulkCreateServlet** (`/api/bulk-create`)
   - 大量タプルの一括作成（デフォルト10万件）
   - バッチサイズ: 100件ずつ
   - 実行時間の測定とレポート

7. **ComplexModelServlet** (`/api/complex-model`)
   - 複雑な認可モデルの作成
   - 10タイプ、35リレーション
   - 階層構造: Organization → Team → Project → Document
   - **現在のステータス**: 実装完了、実行時エラーあり（computed relations定義不備）

8. **BulkCreateComplexServlet** (`/api/bulk-create-complex`)
   - 複雑モデル用の大量データ作成
   - 10万タプル + 2万タプル追加のテストシナリオ

## 複雑なモデルの構造

ComplexModelServletで定義されるモデル:

```
型定義（10タイプ）:
1. user（ユーザー）
2. organization（組織）- owner, admin, member
3. team（チーム）- parent_org, owner, admin, member, viewer
4. project（プロジェクト）- parent_team, owner, editor, viewer, can_delete, can_edit, can_view
5. folder（フォルダ）- parent, owner, editor, viewer
6. document（ドキュメント）- parent_folder, parent_project, owner, editor, viewer, can_delete, can_edit, can_view, can_share
7. workspace（ワークスペース）- owner, member
8. resource（リソース）- owner, reader
9. policy（ポリシー）- admin, enforcer
10. role（ロール）- assignee

階層構造:
Organization
  └── Team
       └── Project
            └── Document
                 └── Folder (親子関係)
```

## ビルドとデプロイ

### ビルド

```powershell
# Mavenを使用してビルド
& "C:\dev\apache-maven-3.9.6\bin\mvn.cmd" clean package
```

### デプロイ（推奨ワークフロー）

Tomcat実行中のWARファイルロック問題を回避するため、以下の手順を実施:

```powershell
# 1. Tomcatを停止
$env:CATALINA_HOME = "c:\dev\apache-tomcat-10.1.20"
& "c:\dev\apache-tomcat-10.1.20\bin\catalina.bat" stop

# 2. webappsをクリーン（オプション）
Remove-Item "c:\dev\apache-tomcat-10.1.20\webapps\openfga-app.war" -ErrorAction SilentlyContinue
Remove-Item "c:\dev\apache-tomcat-10.1.20\webapps\openfga-app" -Recurse -ErrorAction SilentlyContinue

# 3. ビルド
& "C:\dev\apache-maven-3.9.6\bin\mvn.cmd" package

# 4. WARファイルをコピー
Copy-Item "target\openfga-app.war" "c:\dev\apache-tomcat-10.1.20\webapps\" -Force

# 5. Tomcatを起動
$env:JAVA_HOME = "C:\Program Files\Java\jdk-17.0.3.1"
$env:CATALINA_HOME = "c:\dev\apache-tomcat-10.1.20"
& "c:\dev\apache-tomcat-10.1.20\bin\catalina.bat" start
```

## API エンドポイント

### 基本操作

```bash
# ストア作成
POST http://localhost:8888/openfga-app/api/store
Content-Type: application/json
{"name": "test-store"}

# モデル定義
POST http://localhost:8888/openfga-app/api/model

# タプル作成
POST http://localhost:8888/openfga-app/api/tuple
Content-Type: application/json
{"user": "user:alice", "relation": "owner", "object": "document:budget"}

# 権限チェック
GET http://localhost:8888/openfga-app/api/check?user=user:alice&relation=owner&object=document:budget
```

### パフォーマンステスト

```bash
# 10万タプル一括作成
GET http://localhost:8888/openfga-app/api/bulk-create

# 複雑モデル作成
POST http://localhost:8888/openfga-app/api/complex-model

# 複雑モデル用大量データ作成
POST http://localhost:8888/openfga-app/api/bulk-create-complex?storeId={storeId}
```

## 遭遇した課題と解決

### 1. コンパイルエラー

**問題**: `ObjectRelation`のコンストラクタ使用法が不正

```java
// ❌ 誤り
new ObjectRelation("owner")

// ✅ 正しい
new ObjectRelation().relation("owner")
```

### 2. デプロイ時のファイルロック

**問題**: Tomcat実行中にWARファイルが更新できない

**解決**: 停止 → クリーン → ビルド → デプロイ → 起動のワークフローを確立

### 3. OpenFGA検証エラー

**問題**: スキーマ定義がOpenFGA 1.1のバリデーションルールに違反

**解決**: 
- Computed relations (`can_delete`, `can_edit`など) はリレーション定義に含めるが、メタデータには含めない
- または、これらのリレーションに適切な`Userset`の定義を追加

**現在のステータス**: `document`型の`can_delete`リレーション定義が不正のため実行時エラー

### 4. 文字化け問題（未解決）

**問題**: Tomcatのログ出力が文字化け（UTF-8 vs Shift_JIS）

**試行した対策**:
```powershell
# logging.propertiesのエンコーディングをShift_JISに変更
(Get-Content "c:\dev\apache-tomcat-10.1.20\conf\logging.properties") `
  -replace "java.util.logging.ConsoleHandler.encoding = UTF-8", `
           "java.util.logging.ConsoleHandler.encoding = Shift_JIS" `
  | Set-Content "c:\dev\apache-tomcat-10.1.20\conf\logging.properties"
```

**ステータス**: 変更実施済みだが、効果未確認

### 5. Tomcatポート変更

**問題**: デフォルトポート8080がOpenFGAと競合

**解決**: `server.xml`のConnectorポートを8888に変更

```powershell
(Get-Content "c:\dev\apache-tomcat-10.1.20\conf\server.xml") `
  -replace "port=`"8080`"", "port=`"8888`"" `
  | Set-Content "c:\dev\apache-tomcat-10.1.20\conf\server.xml"
```

**実際の設定**: 現在は手動で8888に設定済み

## 使用技術

- **Java**: 17
- **Maven**: 3.9.6
- **Tomcat**: 10.1.20
- **Jakarta Servlet**: 6.0
- **OpenFGA Java SDK**: 0.9.4
- **Jackson**: 2.18.2（JSON処理）
- **SLF4J**: 2.0.9（ログ）

## 現在の状態

### ✅ 完了
- すべてのサーブレットコードの実装
- ビルドとデプロイの手順確立
- 基本的なCRUD操作の動作確認
- 10万タプル一括作成機能の実装

### ⚠️ 動作確認済みだが課題あり
- Tomcat稼働中（ポート8888）
- 複雑モデルの実装完了（実行時エラーあり）

### ❌ 未解決・未実施
- ComplexModelServletの実行時エラー（computed relations定義）
- パフォーマンステスト（10万+2万タプル）の実行
- Tomcatログの文字化け問題
- Tomcatのバックグラウンド実行

## パフォーマンステスト計画

1. **複雑モデルの作成**: `POST /api/complex-model`
2. **初期データ投入**: 10万タプルの作成
3. **追加データ投入**: 2万タプルの追加
4. **測定項目**:
   - 各バッチの処理時間
   - 合計処理時間
   - スループット（タプル/秒）
   - メモリ使用量（オプション）

## トラブルシューティング

### OpenFGAサーバーが起動していない

```powershell
# Dockerでの起動確認
docker ps | Select-String "openfga"
```

### Tomcatが起動しない

```powershell
# プロセス確認
Get-Process java

# ポート確認
netstat -ano | Select-String "8888"

# ログ確認
Get-Content "c:\dev\apache-tomcat-10.1.20\logs\catalina.out" -Tail 50
```

### ビルドエラー

```powershell
# 依存関係の再ダウンロード
& "C:\dev\apache-maven-3.9.6\bin\mvn.cmd" clean install -U

# キャッシュクリア
Remove-Item "$env:USERPROFILE\.m2\repository" -Recurse -Force
```

## 今後の改善案

1. **Computed Relationsの修正**: `can_delete`, `can_edit`等の適切な定義
2. **エラーハンドリング強化**: より詳細なエラーメッセージ
3. **ロギング改善**: 構造化ログとメトリクス収集
4. **テスト追加**: 単体テスト、統合テスト
5. **ドキュメント拡充**: API仕様、アーキテクチャ図
6. **CI/CD**: 自動ビルドとデプロイパイプライン

## ライセンス

このプロジェクトはサンプルアプリケーションです。

## 参考リンク

- [OpenFGA Documentation](https://openfga.dev/docs)
- [OpenFGA Java SDK](https://github.com/openfga/java-sdk)
- [Apache Tomcat](https://tomcat.apache.org/)
- [Jakarta Servlet](https://jakarta.ee/specifications/servlet/)
