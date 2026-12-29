package com.example.data

import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.concurrent.TimeUnit

class GitHubApiException(val status: Int, override val message: String) : Exception(message)

object GitHubValidators {
    private val SLUG_RE = Regex("^[A-Za-z0-9._-]{1,100}$")
    private val BRANCH_FORBIDDEN_RE = Regex("[\\s~^:?*\\[\\\\\\x00-\\x1f\\x7f]|\\.\\.|/\\.|\\.lock$|^/|/$")

    private val BINARY_EXTENSIONS = setOf(
        "png", "jpg", "jpeg", "gif", "webp", "ico", "bmp", "tiff", "avif",
        "pdf", "zip", "tar", "gz", "7z", "rar",
        "woff", "woff2", "ttf", "otf", "eot",
        "mp3", "wav", "ogg", "mp4", "webm", "mov",
        "exe", "dll", "so", "dylib", "wasm", "bin", "class", "jar", "db", "sqlite"
    )

    fun assertValidSlug(value: String, label: String): String {
        val trimmed = value.trim()
        if (!SLUG_RE.matches(trimmed) || trimmed == "." || trimmed == "..") {
            throw GitHubApiException(400, "$label tidak valid.")
        }
        return trimmed
    }

    fun assertValidRepoPath(rawPath: String): String {
        val normalized = rawPath.trimStart('/').trim()
        if (normalized.isEmpty()) {
            throw GitHubApiException(400, "Path file tidak boleh kosong.")
        }
        if (normalized.contains('\\') || Regex("[\\x00-\\x1f\\x7f]").containsMatchIn(normalized)) {
            throw GitHubApiException(400, "Path file mengandung karakter tidak valid.")
        }
        val segments = normalized.split('/')
        for (seg in segments) {
            if (seg.isEmpty() || seg == "." || seg == "..") {
                throw GitHubApiException(400, "Path file tidak valid.")
            }
        }
        return segments.joinToString("/")
    }

    fun assertValidBranchName(rawBranch: String): String {
        val trimmed = rawBranch.trim()
        if (
            trimmed.isEmpty() ||
            trimmed.length > 200 ||
            BRANCH_FORBIDDEN_RE.containsMatchIn(trimmed) ||
            trimmed == "@"
        ) {
            throw GitHubApiException(400, "Nama branch tidak valid.")
        }
        return trimmed
    }

    fun sanitizeHttpsUrl(url: String?): String {
        if (url.isNullOrBlank()) return ""
        return try {
            val uri = Uri.parse(url)
            if (uri.scheme.equals("https", ignoreCase = true) && !uri.host.isNullOrBlank()) {
                url
            } else {
                ""
            }
        } catch (_: Exception) {
            ""
        }
    }

    fun isLikelyBinary(filePath: String, bytes: ByteArray): Boolean {
        val ext = filePath.substringAfterLast('.', "").lowercase()
        if (ext in BINARY_EXTENSIONS) return true
        val sampleLen = minOf(bytes.size, 4096)
        for (i in 0 until sampleLen) {
            if (bytes[i] == 0.toByte()) return true
        }
        return false
    }

    fun encodeSegment(value: String): String =
        URLEncoder.encode(value, StandardCharsets.UTF_8.name()).replace("+", "%20")

    fun encodePathSegments(pathValue: String): String =
        pathValue.split('/').joinToString("/") { encodeSegment(it) }
}

class GitHubApiClient(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()
) {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private suspend fun executeRaw(
        token: String,
        apiPath: String,
        method: String = "GET",
        jsonBody: JSONObject? = null
    ): String = withContext(Dispatchers.IO) {
        val requestBuilder = Request.Builder()
            .url("$GITHUB_API_BASE$apiPath")
            .header("Accept", "application/vnd.github+json")
            .header("Authorization", "Bearer $token")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .header("User-Agent", "KendaliRepo-Android")

        val body = jsonBody?.toString()?.toRequestBody(jsonMediaType)
        when (method) {
            "GET" -> requestBuilder.get()
            "POST" -> requestBuilder.post(body ?: ByteArray(0).toRequestBody(jsonMediaType))
            "PUT" -> requestBuilder.put(body ?: ByteArray(0).toRequestBody(jsonMediaType))
            "PATCH" -> requestBuilder.patch(body ?: ByteArray(0).toRequestBody(jsonMediaType))
            else -> requestBuilder.method(method, body)
        }

        httpClient.newCall(requestBuilder.build()).execute().use { response ->
            if (response.code == 204) return@withContext ""
            val text = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val message = try {
                    JSONObject(text).optString("message").takeIf { it.isNotBlank() }
                } catch (_: Exception) {
                    null
                } ?: "Permintaan GitHub gagal (HTTP ${response.code})."
                throw GitHubApiException(response.code, message)
            }
            text
        }
    }

    suspend fun requestDeviceCode(clientId: String): DeviceCodeResponse = withContext(Dispatchers.IO) {
        val formBody = FormBody.Builder()
            .add("client_id", clientId)
            .add("scope", "repo read:user")
            .build()
        val request = Request.Builder()
            .url("https://github.com/login/device/code")
            .header("Accept", "application/json")
            .post(formBody)
            .build()
        httpClient.newCall(request).execute().use { resp ->
            val text = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw GitHubApiException(resp.code, "Gagal memulai OAuth Device Flow GitHub.")
            }
            val json = JSONObject(text)
            if (json.has("error")) {
                throw GitHubApiException(
                    400,
                    json.optString("error_description", json.optString("error", "OAuth gagal."))
                )
            }
            DeviceCodeResponse(
                deviceCode = json.getString("device_code"),
                userCode = json.getString("user_code"),
                verificationUri = GitHubValidators.sanitizeHttpsUrl(
                    json.optString("verification_uri", "https://github.com/login/device")
                ).ifEmpty { "https://github.com/login/device" },
                expiresIn = json.optInt("expires_in", 900),
                interval = json.optInt("interval", 5)
            )
        }
    }

    sealed class DevicePollResult {
        data class Success(val accessToken: String) : DevicePollResult()
        data object Pending : DevicePollResult()
        data object SlowDown : DevicePollResult()
        data class Error(val message: String) : DevicePollResult()
    }

    suspend fun pollDeviceAccessToken(clientId: String, deviceCode: String): DevicePollResult =
        withContext(Dispatchers.IO) {
            val formBody = FormBody.Builder()
                .add("client_id", clientId)
                .add("device_code", deviceCode)
                .add("grant_type", "urn:ietf:params:oauth:grant-type:device_code")
                .build()
            val request = Request.Builder()
                .url("https://github.com/login/oauth/access_token")
                .header("Accept", "application/json")
                .post(formBody)
                .build()
            httpClient.newCall(request).execute().use { resp ->
                val text = resp.body?.string().orEmpty()
                val json = try {
                    JSONObject(text)
                } catch (_: Exception) {
                    return@withContext DevicePollResult.Error("Respons OAuth tidak valid.")
                }
                val token = json.optString("access_token")
                if (token.isNotBlank()) {
                    return@withContext DevicePollResult.Success(token)
                }
                when (json.optString("error")) {
                    "authorization_pending" -> DevicePollResult.Pending
                    "slow_down" -> DevicePollResult.SlowDown
                    "expired_token" -> DevicePollResult.Error("Kode OAuth kadaluarsa. Silakan ulangi.")
                    "access_denied" -> DevicePollResult.Error("Akses GitHub ditolak oleh pengguna.")
                    else -> DevicePollResult.Error(
                        json.optString("error_description", "Autentikasi GitHub gagal.")
                    )
                }
            }
        }

    suspend fun fetchUser(token: String): GitHubUser {
        val raw = JSONObject(executeRaw(token, "/user"))
        return GitHubUser(
            id = raw.optLong("id"),
            login = raw.optString("login"),
            name = raw.optString("name").takeIf { it.isNotBlank() && it != "null" },
            avatarUrl = GitHubValidators.sanitizeHttpsUrl(raw.optString("avatar_url")),
            htmlUrl = GitHubValidators.sanitizeHttpsUrl(raw.optString("html_url"))
        )
    }

    suspend fun listUserRepos(token: String): List<RepoSummary> {
        val arr = JSONArray(
            executeRaw(
                token,
                "/user/repos?sort=updated&per_page=100&affiliation=owner,collaborator,organization_member"
            )
        )
        return buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                val r = arr.getJSONObject(i)
                val ownerJson = r.optJSONObject("owner") ?: JSONObject()
                val permJson = r.optJSONObject("permissions")
                add(
                    RepoSummary(
                        id = r.optLong("id"),
                        name = r.optString("name"),
                        fullName = r.optString("full_name"),
                        owner = RepoOwner(
                            login = ownerJson.optString("login"),
                            avatarUrl = GitHubValidators.sanitizeHttpsUrl(ownerJson.optString("avatar_url"))
                        ),
                        isPrivate = r.optBoolean("private", false),
                        description = r.optString("description").takeIf { it.isNotBlank() && it != "null" },
                        htmlUrl = GitHubValidators.sanitizeHttpsUrl(r.optString("html_url")),
                        defaultBranch = r.optString("default_branch", "main"),
                        language = r.optString("language").takeIf { it.isNotBlank() && it != "null" },
                        updatedAt = r.optString("updated_at"),
                        pushedAt = r.optString("pushed_at"),
                        stargazersCount = r.optInt("stargazers_count", 0),
                        size = r.optInt("size", 0),
                        permissions = RepoPermissions(
                            admin = permJson?.optBoolean("admin", false) ?: false,
                            push = permJson?.optBoolean("push", false) ?: false,
                            pull = permJson?.optBoolean("pull", false) ?: false
                        )
                    )
                )
            }
        }
    }

    suspend fun listBranches(token: String, owner: String, repo: String): List<BranchSummary> {
        val safeOwner = GitHubValidators.assertValidSlug(owner, "Owner")
        val safeRepo = GitHubValidators.assertValidSlug(repo, "Repositori")
        val arr = JSONArray(
            executeRaw(
                token,
                "/repos/${GitHubValidators.encodeSegment(safeOwner)}/${GitHubValidators.encodeSegment(safeRepo)}/branches?per_page=100"
            )
        )
        return buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                val b = arr.getJSONObject(i)
                val commit = b.optJSONObject("commit")
                add(
                    BranchSummary(
                        name = b.optString("name"),
                        commitSha = commit?.optString("sha").orEmpty(),
                        isProtected = b.optBoolean("protected", false)
                    )
                )
            }
        }
    }

    suspend fun createBranch(
        token: String,
        owner: String,
        repo: String,
        newBranch: String,
        fromBranch: String
    ): Pair<String, String> {
        val safeOwner = GitHubValidators.assertValidSlug(owner, "Owner")
        val safeRepo = GitHubValidators.assertValidSlug(repo, "Repositori")
        val safeNew = GitHubValidators.assertValidBranchName(newBranch)
        val safeFrom = GitHubValidators.assertValidBranchName(fromBranch)
        val repoPath = "/repos/${GitHubValidators.encodeSegment(safeOwner)}/${GitHubValidators.encodeSegment(safeRepo)}"

        val baseRef = JSONObject(
            executeRaw(token, "$repoPath/git/ref/heads/${GitHubValidators.encodePathSegments(safeFrom)}")
        )
        val sha = baseRef.getJSONObject("object").getString("sha")

        val payload = JSONObject().apply {
            put("ref", "refs/heads/$safeNew")
            put("sha", sha)
        }
        executeRaw(token, "$repoPath/git/refs", method = "POST", jsonBody = payload)
        return safeNew to sha
    }

    suspend fun getRepoTree(
        token: String,
        owner: String,
        repo: String,
        branch: String
    ): RepoTreeResult {
        val safeOwner = GitHubValidators.assertValidSlug(owner, "Owner")
        val safeRepo = GitHubValidators.assertValidSlug(repo, "Repositori")
        val safeBranch = GitHubValidators.assertValidBranchName(branch)
        val repoPath = "/repos/${GitHubValidators.encodeSegment(safeOwner)}/${GitHubValidators.encodeSegment(safeRepo)}"

        return try {
            val refData = JSONObject(
                executeRaw(token, "$repoPath/git/ref/heads/${GitHubValidators.encodePathSegments(safeBranch)}")
            )
            val commitSha = refData.getJSONObject("object").getString("sha")
            val commitData = JSONObject(
                executeRaw(token, "$repoPath/git/commits/${GitHubValidators.encodeSegment(commitSha)}")
            )
            val treeSha = commitData.getJSONObject("tree").getString("sha")
            val treeData = JSONObject(
                executeRaw(token, "$repoPath/git/trees/${GitHubValidators.encodeSegment(treeSha)}?recursive=1")
            )
            val arr = treeData.optJSONArray("tree") ?: JSONArray()
            val nodes = buildList {
                for (i in 0 until arr.length()) {
                    val item = arr.getJSONObject(i)
                    val type = when (item.optString("type")) {
                        "blob" -> TreeNodeType.BLOB
                        "tree" -> TreeNodeType.TREE
                        else -> continue
                    }
                    add(
                        TreeNode(
                            path = item.optString("path"),
                            type = type,
                            sha = item.optString("sha"),
                            size = if (item.has("size")) item.optLong("size") else null
                        )
                    )
                }
            }
            RepoTreeResult(
                tree = nodes,
                truncated = treeData.optBoolean("truncated", false),
                commitSha = commitSha
            )
        } catch (err: GitHubApiException) {
            if (err.status == 404 || err.status == 409) {
                RepoTreeResult(emptyList(), truncated = false, commitSha = null)
            } else {
                throw err
            }
        }
    }

    suspend fun getRepoFile(
        token: String,
        owner: String,
        repo: String,
        filePath: String,
        branch: String
    ): FileContent {
        val safeOwner = GitHubValidators.assertValidSlug(owner, "Owner")
        val safeRepo = GitHubValidators.assertValidSlug(repo, "Repositori")
        val safePath = GitHubValidators.assertValidRepoPath(filePath)
        val safeBranch = GitHubValidators.assertValidBranchName(branch)
        val repoPath = "/repos/${GitHubValidators.encodeSegment(safeOwner)}/${GitHubValidators.encodeSegment(safeRepo)}"

        val data = JSONObject(
            executeRaw(
                token,
                "$repoPath/contents/${GitHubValidators.encodePathSegments(safePath)}?ref=${GitHubValidators.encodeSegment(safeBranch)}"
            )
        )
        if (data.optString("type") != "file") {
            throw GitHubApiException(400, "Item yang dipilih bukan file.")
        }

        val sha = data.getString("sha")
        val encodedContent = data.optString("content")
        val encoding = data.optString("encoding")
        val rawBytes: ByteArray = if (encodedContent.isNotEmpty() && encoding == "base64") {
            Base64.decode(encodedContent.replace(Regex("\\s"), ""), Base64.DEFAULT)
        } else {
            val blob = JSONObject(
                executeRaw(token, "$repoPath/git/blobs/${GitHubValidators.encodeSegment(sha)}")
            )
            Base64.decode(blob.optString("content").replace(Regex("\\s"), ""), Base64.DEFAULT)
        }

        val binary = GitHubValidators.isLikelyBinary(safePath, rawBytes)
        return FileContent(
            path = data.optString("path", safePath),
            sha = sha,
            size = data.optLong("size", rawBytes.size.toLong()),
            content = if (binary) "" else String(rawBytes, StandardCharsets.UTF_8),
            isBinary = binary,
            htmlUrl = GitHubValidators.sanitizeHttpsUrl(data.optString("html_url"))
        )
    }

    suspend fun commitBatchChanges(
        token: String,
        owner: String,
        repo: String,
        branch: String,
        newBranch: String?,
        message: String,
        changes: List<StagedChange>
    ): CommitBatchResult {
        val safeOwner = GitHubValidators.assertValidSlug(owner, "Owner")
        val safeRepo = GitHubValidators.assertValidSlug(repo, "Repositori")
        val baseBranch = GitHubValidators.assertValidBranchName(branch)
        val targetBranch = if (!newBranch.isNullOrBlank()) {
            GitHubValidators.assertValidBranchName(newBranch)
        } else {
            baseBranch
        }
        val commitMessage = message.trim()
        if (commitMessage.isEmpty()) {
            throw GitHubApiException(400, "Pesan commit wajib diisi.")
        }
        if (changes.isEmpty()) {
            throw GitHubApiException(400, "Tidak ada perubahan file untuk di-commit.")
        }
        if (changes.size > 100) {
            throw GitHubApiException(400, "Maksimal 100 file dalam satu commit sekaligus.")
        }

        val sanitized = changes.map { c ->
            c.copy(path = GitHubValidators.assertValidRepoPath(c.path))
        }
        val repoPath = "/repos/${GitHubValidators.encodeSegment(safeOwner)}/${GitHubValidators.encodeSegment(safeRepo)}"

        var baseCommitSha: String? = null
        var baseTreeSha: String? = null
        try {
            val refData = JSONObject(
                executeRaw(token, "$repoPath/git/ref/heads/${GitHubValidators.encodePathSegments(baseBranch)}")
            )
            baseCommitSha = refData.getJSONObject("object").getString("sha")
            val commitData = JSONObject(
                executeRaw(token, "$repoPath/git/commits/${GitHubValidators.encodeSegment(baseCommitSha)}")
            )
            baseTreeSha = commitData.getJSONObject("tree").getString("sha")
        } catch (err: GitHubApiException) {
            if (err.status != 404 && err.status != 409) throw err
        }

        // Empty repository initialization via Contents API
        if (baseCommitSha == null || baseTreeSha == null) {
            var lastSha = ""
            var count = 0
            for (change in sanitized) {
                if (change.action == ChangeAction.DELETE) continue
                val b64 = Base64.encodeToString(
                    change.content.toByteArray(StandardCharsets.UTF_8),
                    Base64.NO_WRAP
                )
                val payload = JSONObject().apply {
                    put("message", commitMessage)
                    put("content", b64)
                    put("branch", targetBranch)
                }
                val res = JSONObject(
                    executeRaw(
                        token,
                        "$repoPath/contents/${GitHubValidators.encodePathSegments(change.path)}",
                        method = "PUT",
                        jsonBody = payload
                    )
                )
                lastSha = res.getJSONObject("commit").getString("sha")
                count++
            }
            return CommitBatchResult(
                commitSha = lastSha,
                branch = targetBranch,
                htmlUrl = GitHubValidators.sanitizeHttpsUrl("https://github.com/$safeOwner/$safeRepo/commit/$lastSha"),
                filesCount = count
            )
        }

        // Create blobs and tree entries
        val treeArray = JSONArray()
        for (change in sanitized) {
            val entry = JSONObject().apply {
                put("path", change.path)
                put("mode", "100644")
                put("type", "blob")
            }
            if (change.action == ChangeAction.DELETE) {
                entry.put("sha", JSONObject.NULL)
            } else {
                val b64 = Base64.encodeToString(
                    change.content.toByteArray(StandardCharsets.UTF_8),
                    Base64.NO_WRAP
                )
                val blobPayload = JSONObject().apply {
                    put("content", b64)
                    put("encoding", "base64")
                }
                val blobRes = JSONObject(
                    executeRaw(token, "$repoPath/git/blobs", method = "POST", jsonBody = blobPayload)
                )
                entry.put("sha", blobRes.getString("sha"))
            }
            treeArray.put(entry)
        }

        val newTreePayload = JSONObject().apply {
            put("base_tree", baseTreeSha)
            put("tree", treeArray)
        }
        val newTree = JSONObject(
            executeRaw(token, "$repoPath/git/trees", method = "POST", jsonBody = newTreePayload)
        )

        val commitPayload = JSONObject().apply {
            put("message", commitMessage)
            put("tree", newTree.getString("sha"))
            put("parents", JSONArray().put(baseCommitSha))
        }
        val newCommit = JSONObject(
            executeRaw(token, "$repoPath/git/commits", method = "POST", jsonBody = commitPayload)
        )
        val newCommitSha = newCommit.getString("sha")

        if (!newBranch.isNullOrBlank() && targetBranch != baseBranch) {
            val refPayload = JSONObject().apply {
                put("ref", "refs/heads/$targetBranch")
                put("sha", newCommitSha)
            }
            executeRaw(token, "$repoPath/git/refs", method = "POST", jsonBody = refPayload)
        } else {
            val refPayload = JSONObject().apply {
                put("sha", newCommitSha)
                put("force", false)
            }
            executeRaw(
                token,
                "$repoPath/git/refs/heads/${GitHubValidators.encodePathSegments(targetBranch)}",
                method = "PATCH",
                jsonBody = refPayload
            )
        }

        return CommitBatchResult(
            commitSha = newCommitSha,
            branch = targetBranch,
            htmlUrl = GitHubValidators.sanitizeHttpsUrl(newCommit.optString("html_url")),
            filesCount = sanitized.size
        )
    }

    suspend fun listCommits(
        token: String,
        owner: String,
        repo: String,
        branch: String
    ): List<CommitSummary> {
        val safeOwner = GitHubValidators.assertValidSlug(owner, "Owner")
        val safeRepo = GitHubValidators.assertValidSlug(repo, "Repositori")
        val safeBranch = GitHubValidators.assertValidBranchName(branch)
        val repoPath = "/repos/${GitHubValidators.encodeSegment(safeOwner)}/${GitHubValidators.encodeSegment(safeRepo)}"

        return try {
            val arr = JSONArray(
                executeRaw(
                    token,
                    "$repoPath/commits?sha=${GitHubValidators.encodeSegment(safeBranch)}&per_page=30"
                )
            )
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val c = arr.getJSONObject(i)
                    val commitObj = c.optJSONObject("commit") ?: JSONObject()
                    val commitAuthor = commitObj.optJSONObject("author")
                    val ghAuthor = c.optJSONObject("author")
                    val login = ghAuthor?.optString("login")?.takeIf { it.isNotBlank() && it != "null" }
                    add(
                        CommitSummary(
                            sha = c.optString("sha"),
                            message = commitObj.optString("message"),
                            authorName = commitAuthor?.optString("name")?.takeIf { it.isNotBlank() }
                                ?: login
                                ?: "Unknown",
                            authorLogin = login,
                            authorAvatar = GitHubValidators.sanitizeHttpsUrl(ghAuthor?.optString("avatar_url")),
                            date = commitAuthor?.optString("date").orEmpty(),
                            htmlUrl = GitHubValidators.sanitizeHttpsUrl(c.optString("html_url"))
                        )
                    )
                }
            }
        } catch (err: GitHubApiException) {
            if (err.status == 404 || err.status == 409) emptyList() else throw err
        }
    }

    suspend fun createPullRequest(
        token: String,
        owner: String,
        repo: String,
        title: String,
        body: String,
        head: String,
        base: String
    ): PullRequestResult {
        val safeOwner = GitHubValidators.assertValidSlug(owner, "Owner")
        val safeRepo = GitHubValidators.assertValidSlug(repo, "Repositori")
        val safeHead = GitHubValidators.assertValidBranchName(head)
        val safeBase = GitHubValidators.assertValidBranchName(base)
        val safeTitle = title.trim()
        if (safeTitle.isEmpty()) {
            throw GitHubApiException(400, "Judul Pull Request wajib diisi.")
        }
        val payload = JSONObject().apply {
            put("title", safeTitle)
            put("body", body)
            put("head", safeHead)
            put("base", safeBase)
        }
        val pr = JSONObject(
            executeRaw(
                token,
                "/repos/${GitHubValidators.encodeSegment(safeOwner)}/${GitHubValidators.encodeSegment(safeRepo)}/pulls",
                method = "POST",
                jsonBody = payload
            )
        )
        return PullRequestResult(
            number = pr.getInt("number"),
            htmlUrl = GitHubValidators.sanitizeHttpsUrl(pr.optString("html_url")),
            title = pr.optString("title", safeTitle)
        )
    }

    companion object {
        private const val GITHUB_API_BASE = "https://api.github.com"
    }
}
