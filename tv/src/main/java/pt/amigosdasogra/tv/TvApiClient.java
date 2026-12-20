package pt.amigosdasogra.tv;

import android.util.Base64;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/** HTTPS client for the independent TV authorization API. */
public final class TvApiClient {
    // Proposed hostname; DNS/TLS deployment is intentionally separate.
    private static final String BASE_URL = "https://api-tv.amigosdasogra.pt/v1";

    private TvApiClient() {}

    private static JSONObject post(String path, JSONObject body) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(BASE_URL + path).openConnection();
        connection.setRequestMethod("POST");
        connection.setConnectTimeout(10000);
        connection.setReadTimeout(15000);
        connection.setDoOutput(true);
        connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
        connection.setRequestProperty("Accept", "application/json");
        byte[] payload = body.toString().getBytes(StandardCharsets.UTF_8);
        try (OutputStream out = connection.getOutputStream()) {
            out.write(payload);
        }
        int status = connection.getResponseCode();
        InputStream stream = status >= 200 && status < 300
            ? connection.getInputStream() : connection.getErrorStream();
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        if (stream != null) {
            try (InputStream in = stream) {
                byte[] buffer = new byte[2048];
                int count;
                while ((count = in.read(buffer)) != -1) bytes.write(buffer, 0, count);
            }
        }
        String response = new String(bytes.toByteArray(), StandardCharsets.UTF_8);
        connection.disconnect();
        JSONObject json = response.isEmpty() ? new JSONObject() : new JSONObject(response);
        if (status < 200 || status >= 300) {
            String detail = json.optString("detail", "Erro HTTP " + status);
            throw new ApiException(status, detail);
        }
        return json;
    }

    public static LoginResult login(String mac, String publicKey) throws Exception {
        JSONObject challengeRequest = new JSONObject();
        challengeRequest.put("mac", mac);
        challengeRequest.put("public_key", publicKey);
        JSONObject challenge = post("/device/challenge", challengeRequest);

        byte[] nonce = Base64.decode(challenge.getString("nonce"), Base64.DEFAULT);
        String signature = DeviceIdentity.signChallenge(nonce);

        JSONObject loginRequest = new JSONObject();
        loginRequest.put("mac", mac);
        loginRequest.put("challenge_id", challenge.getString("challenge_id"));
        loginRequest.put("signature", signature);
        JSONObject session = post("/device/login", loginRequest);
        return new LoginResult(session.getString("access_token"),
            session.optInt("expires_in", 3600));
    }

    public static final class LoginResult {
        public final String accessToken;
        public final int expiresIn;
        LoginResult(String token, int expires) {
            accessToken = token;
            expiresIn = expires;
        }
    }

    public static final class ApiException extends Exception {
        public final int statusCode;
        ApiException(int status, String message) {
            super(message);
            statusCode = status;
        }
    }
}
