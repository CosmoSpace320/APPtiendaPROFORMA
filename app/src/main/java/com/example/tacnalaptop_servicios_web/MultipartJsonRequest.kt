package com.example.tacnalaptop_servicios_web

import com.android.volley.ParseError
import com.android.volley.Request
import com.android.volley.Response
import com.android.volley.NetworkResponse
import com.android.volley.toolbox.HttpHeaderParser
import org.json.JSONException
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.nio.charset.Charset

class MultipartJsonRequest(
    url: String,
    private val fields: Map<String, String>,
    private val fileField: String,
    private val fileName: String,
    private val mimeType: String,
    private val fileBytes: ByteArray,
    private val headers: Map<String, String>,
    listener: Response.Listener<JSONObject>,
    errorListener: Response.ErrorListener
) : Request<JSONObject>(Method.POST, url, errorListener) {
    private val boundary = "TACNALAPTOP-${System.currentTimeMillis()}"

    init {
        setShouldCache(false)
    }

    private val responseListener = listener

    override fun getHeaders(): MutableMap<String, String> = headers.toMutableMap()

    override fun getBodyContentType(): String = "multipart/form-data; boundary=$boundary"

    override fun getBody(): ByteArray {
        val output = ByteArrayOutputStream()
        val lineBreak = "\r\n"

        fields.forEach { (name, value) ->
            output.write("--$boundary$lineBreak".toByteArray(Charsets.UTF_8))
            output.write(
                "Content-Disposition: form-data; name=\"$name\"$lineBreak".toByteArray(Charsets.UTF_8)
            )
            output.write("Content-Type: text/plain; charset=UTF-8$lineBreak$lineBreak".toByteArray(Charsets.UTF_8))
            output.write(value.toByteArray(Charsets.UTF_8))
            output.write(lineBreak.toByteArray(Charsets.UTF_8))
        }

        val safeFileName = fileName.replace("\"", "_").replace("\r", "_").replace("\n", "_")
        output.write("--$boundary$lineBreak".toByteArray(Charsets.UTF_8))
        output.write(
            "Content-Disposition: form-data; name=\"$fileField\"; filename=\"$safeFileName\"$lineBreak"
                .toByteArray(Charsets.UTF_8)
        )
        output.write("Content-Type: $mimeType$lineBreak$lineBreak".toByteArray(Charsets.UTF_8))
        output.write(fileBytes)
        output.write(lineBreak.toByteArray(Charsets.UTF_8))
        output.write("--$boundary--$lineBreak".toByteArray(Charsets.UTF_8))
        return output.toByteArray()
    }

    override fun parseNetworkResponse(response: NetworkResponse): Response<JSONObject> {
        return try {
            val charset = HttpHeaderParser.parseCharset(response.headers, "utf-8")
            val body = String(response.data, Charset.forName(charset))
            Response.success(JSONObject(body), HttpHeaderParser.parseCacheHeaders(response))
        } catch (error: JSONException) {
            Response.error(ParseError(error))
        } catch (error: IllegalArgumentException) {
            Response.error(ParseError(error))
        }
    }

    override fun deliverResponse(response: JSONObject) {
        responseListener.onResponse(response)
    }
}
