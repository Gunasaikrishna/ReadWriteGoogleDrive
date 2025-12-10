//package com.example.adstracking
//
//import android.Manifest
//import android.annotation.SuppressLint
//import android.content.ContentValues
//import android.content.Context
//import android.content.Intent
//import android.net.Uri
//import android.os.Bundle
//import android.provider.MediaStore
//import android.widget.ArrayAdapter
//import android.widget.LinearLayout
//import android.widget.Spinner
//import android.widget.Toast
//import androidx.activity.enableEdgeToEdge
//import androidx.activity.result.contract.ActivityResultContracts
//import androidx.appcompat.app.AlertDialog
//import androidx.appcompat.app.AppCompatActivity
//import androidx.appcompat.widget.AppCompatEditText
//import androidx.appcompat.widget.AppCompatSpinner
//import androidx.exifinterface.media.ExifInterface
//import com.google.android.gms.auth.api.signin.GoogleSignIn
//import com.google.android.gms.auth.api.signin.GoogleSignInAccount
//import com.google.android.gms.auth.api.signin.GoogleSignInOptions
//import com.google.android.gms.common.api.Scope
//import com.google.android.gms.location.LocationServices
//import com.google.api.client.googleapis.extensions.android.gms.auth.GoogleAccountCredential
//import com.google.api.client.http.ByteArrayContent
//import com.google.api.client.http.InputStreamContent
//import com.google.api.client.http.javanet.NetHttpTransport
//import com.google.api.client.json.gson.GsonFactory
//import com.google.api.services.drive.Drive
//import com.google.api.services.drive.DriveScopes
//import com.google.api.services.drive.model.File
//import java.io.FileOutputStream
//import java.text.SimpleDateFormat
//import java.util.*
//import kotlin.concurrent.thread
//
//class MainActivity : AppCompatActivity() {
//
//    private var imageUri: Uri? = null
//    private lateinit var driveService: Drive
//
//    private val PREFS = "ads_prefs"
//    // Removed: The PREF_SIGNED_IN flag is unreliable for service state
//    // private val PREF_SIGNED_IN = "signed_in"
//
//    private var pendingTileName = ""
//    private var pendingDistrict = ""
//    private var pendingCategory = ""
//
//    // Folder cache to reduce repeated Drive queries
//    private val folderCache = mutableMapOf<String, String>()
//    private lateinit var spinnerDistrict: AppCompatSpinner
//    private lateinit var spinnerCategory: AppCompatEditText
//
//    private lateinit var loadingDialog: AlertDialog
//
//    // -----------------------------
//    // Permissions launcher
//    // -----------------------------
//    private val permissionLauncher =
//        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { }
//
//    // -----------------------------
//    // Camera launcher
//    // -----------------------------
//    private val cameraLauncher =
//        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
//            if (result.resultCode == RESULT_OK && imageUri != null) {
//                // ADDED CHECK: Ensure driveService is initialized before proceeding to upload
//                if (::driveService.isInitialized) {
//                    getLocationAndUpload()
//                } else {
//                    Toast.makeText(this, "Sign-in required before upload.", Toast.LENGTH_LONG).show()
//                }
//            } else {
//                Toast.makeText(this, "Camera cancelled", Toast.LENGTH_SHORT).show()
//            }
//        }
//
//    // -----------------------------
//    // Google Sign-In launcher
//    // -----------------------------
//    private val googleSignInLauncher =
//        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
//            val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
//            try {
//                val account = task.getResult(Exception::class.java)
//                if (account != null) {
//                    // Initialize the Drive service immediately upon successful sign-in
//                    // Removed: Setting PREF_SIGNED_IN
//                    initDriveService(account)
//                    Toast.makeText(this, "Signed in: ${account.email}", Toast.LENGTH_SHORT).show()
//                }
//            } catch (e: Exception) {
//                e.printStackTrace()
//                Toast.makeText(this, "Sign-in failed: ${e.message}", Toast.LENGTH_LONG).show()
//            }
//        }
//
//    @SuppressLint("MissingInflatedId", "MissingPermission")
//    override fun onCreate(savedInstanceState: Bundle?) {
//        super.onCreate(savedInstanceState)
//        enableEdgeToEdge()
//        setContentView(R.layout.activity_main)
//
//        // Request camera & location permissions
//        permissionLauncher.launch(
//            arrayOf(
//                Manifest.permission.CAMERA,
//                Manifest.permission.ACCESS_FINE_LOCATION,
//                Manifest.permission.ACCESS_COARSE_LOCATION
//            )
//        )
//
//        // NEW: Check if the user is already signed in from a previous session and re-initialize driveService
//        checkAndInitDriveService()
//
//        // If no account was found in the check, initiate the sign-in flow
//        if (!::driveService.isInitialized) {
//            startGoogleSignIn()
//        }
//
//        // Spinners
//         spinnerDistrict = findViewById<AppCompatSpinner>(R.id.spinnerDistrict)
//        spinnerCategory = findViewById<AppCompatEditText>(R.id.etCampaign)
//
//        val districts = listOf(
//            "Select District",
//            "Alluri Sitharama Raju",
//            "Anakapalli",
//            "Anantapur",
//            "Annamayya",
//            "Bapatla",
//            "Chittoor",
//            "Dr. B. R. Ambedkar Konaseema",
//            "East Godavari",
//            "Eluru",
//            "Guntur",
//            "Kakinada",
//            "Krishna",
//            "Kurnool",
//            "Nandyal",
//            "Nellore",
//            "NTR District",
//            "Palnadu",
//            "Parvathipuram Manyam",
//            "Prakasam",
//            "Srikakulam",
//            "Sri Potti Sriramulu Nellore",
//            "Sri Sathya Sai",
//            "Tirupati",
//            "Visakhapatnam",
//            "Vizianagaram",
//            "West Godavari",
//            "YSR Kadapa"
//        )
//
//        spinnerDistrict.adapter =
//            ArrayAdapter(this, android.R.layout.simple_spinner_item, districts).apply {
//                setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
//            }
////        spinnerCategory.adapter =
////            ArrayAdapter(this, android.R.layout.simple_spinner_item, categories).apply {
////                setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
////            }
//
//        // Removed: Old SharedPreferences check 'if (!signedIn) startGoogleSignIn()'
//
//        // Tile/layout click listeners
//        val tileIds = listOf(
//            R.id.tileTeam to "Hoardings/Unipoles",
//            R.id.tileTarget to "Pillar Boards",
//            R.id.tileAnalytics to "Auto Backs",
//            R.id.tileRewards to "Digital Wall Printings" ,
//            R.id.swachaa to "Swachha Radhas",
//            R.id.centerMedians to "Center Medians",
//        )
//
//        tileIds.forEach { (id, name) ->
//            findViewById<LinearLayout>(id).setOnClickListener {
//
//                // FIXED CHECK: Use the correct method to check if the service is ready
//                if (!::driveService.isInitialized) {
//                    Toast.makeText(this, "Please sign in first", Toast.LENGTH_SHORT).show()
//                    startGoogleSignIn()
//                    return@setOnClickListener
//                }
//
//                val district = spinnerDistrict.selectedItem?.toString() ?: ""
//                val category = spinnerCategory.text?.toString() ?: ""
//                if (district == "Select District" || category.isEmpty()) {
//                    Toast.makeText(this, "Please select District and Category first", Toast.LENGTH_SHORT).show()
//                    return@setOnClickListener
//                }
//
//                pendingTileName = name
//                pendingDistrict = district
//                pendingCategory = category
//
//                openCamera()
//            }
//        }
//
//        loadingDialog = AlertDialog.Builder(this)
//            .setView(layoutInflater.inflate(R.layout.loading_layout, null)) // create a simple progress bar layout
//            .setCancelable(false)
//            .create()
//
//    }
//
//    // -----------------------------
//    // NEW: Check for existing sign-in and initialize Drive Service
//    // -----------------------------
//    private fun checkAndInitDriveService() {
//        val lastAccount = GoogleSignIn.getLastSignedInAccount(this)
//        if (lastAccount != null) {
//            initDriveService(lastAccount)
//            // Optional: Show a quick message that we re-initialized the connection
//            Toast.makeText(this, "Drive connection re-established for ${lastAccount.email}", Toast.LENGTH_SHORT).show()
//        }
//    }
//
//    // -----------------------------
//    // Start Google Sign-In
//    // -----------------------------
//    private fun startGoogleSignIn() {
//        val options = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
//            .requestEmail()
//            .requestIdToken("799734987330-gnl4sqdhaimfs0jhlgnnqe93a0utt4ci.apps.googleusercontent.com") // <-- Your Web Client ID
//            .requestScopes(Scope(DriveScopes.DRIVE_FILE))
//            .build()
//        val client = GoogleSignIn.getClient(this, options)
//        googleSignInLauncher.launch(client.signInIntent)
//    }
//
//    // -----------------------------
//    // Initialize Drive Service
//    // -----------------------------
//    private fun initDriveService(account: GoogleSignInAccount) {
//        val credential = GoogleAccountCredential.usingOAuth2(
//            this,
//            listOf(DriveScopes.DRIVE_FILE)
//        )
//        credential.selectedAccount = account.account
//        driveService = Drive.Builder(
//            NetHttpTransport(),
//            GsonFactory(),
//            credential
//        ).setApplicationName("AdsTracking").build()
//    }
//
//    // -----------------------------
//    // Open Camera
//    // -----------------------------
//    private fun openCamera() {
//        val values = ContentValues().apply {
//            put(MediaStore.Images.Media.TITLE, "IMG_${System.currentTimeMillis()}")
//            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
//        }
//        imageUri = contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
//        val intent = Intent(MediaStore.ACTION_IMAGE_CAPTURE).apply {
//            putExtra(MediaStore.EXTRA_OUTPUT, imageUri)
//        }
//        cameraLauncher.launch(intent)
//    }
//
//    // -----------------------------
//    // Get Location & upload
//    // -----------------------------
//    @SuppressLint("MissingPermission")
//    private fun getLocationAndUpload() {
//        val fused = LocationServices.getFusedLocationProviderClient(this)
//        fused.lastLocation.addOnSuccessListener { loc ->
//            val lat = loc?.latitude ?: 0.0
//            val lng = loc?.longitude ?: 0.0
//            processImageAndUpload(lat, lng)
//        }.addOnFailureListener {
//            processImageAndUpload(0.0, 0.0)
//        }
//    }
//
//    // -----------------------------
//    // Process Image & Upload
//    // -----------------------------
//    private fun processImageAndUpload(lat: Double, lng: Double) {
//
//        // Safety check for Drive
//        if (!::driveService.isInitialized) {
//            Toast.makeText(this, "Upload failed: Drive not initialized.", Toast.LENGTH_LONG).show()
//            return
//        }
//
//        val imgUri = imageUri ?: run {
//            Toast.makeText(this, "Image URI missing", Toast.LENGTH_SHORT).show()
//            return
//        }
//
//        // 👉 SHOW LOADING
//        runOnUiThread { loadingDialog.show() }
//
//        thread {
//            try {
//
//                // Create temp file
//                val tempFile = kotlin.io.path.createTempFile(suffix = ".jpg").toFile()
//                contentResolver.openInputStream(imgUri).use { input ->
//                    FileOutputStream(tempFile).use { out ->
//                        input?.copyTo(out)
//                    }
//                }
//
//                // Write EXIF GPS
//                val exif = ExifInterface(tempFile.absolutePath)
//                if (lat != 0.0 || lng != 0.0) exif.setLatLong(lat, lng)
//                exif.setAttribute(
//                    ExifInterface.TAG_GPS_DATESTAMP,
//                    SimpleDateFormat("yyyy:MM:dd", Locale.US).format(Date())
//                )
//                val utc = SimpleDateFormat("HH:mm:ss", Locale.US).apply {
//                    timeZone = TimeZone.getTimeZone("UTC")
//                }
//                exif.setAttribute(ExifInterface.TAG_GPS_TIMESTAMP, utc.format(Date()))
//                exif.saveAttributes()
//
//                // Create folder structure
//                val districtFolderId = getOrCreateFolderCached(pendingDistrict)
//                val categoryFolderId = getOrCreateFolderCached(pendingCategory, districtFolderId)
//                val tileFolderId = getOrCreateFolderCached(pendingTileName, categoryFolderId)
//
//                val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
//                val fileName = "${pendingDistrict}_${pendingCategory}_${pendingTileName}_${timestamp}.jpg"
//
//                // Upload image
//                val fileMeta = File().apply {
//                    name = fileName
//                    parents = listOf(tileFolderId)
//                }
//                val mediaContent = InputStreamContent("image/jpeg", tempFile.inputStream())
//                driveService.files().create(fileMeta, mediaContent).execute()
//
//                // Upload info txt
//                val infoText = """
//                fileName: $fileName
//                district: $pendingDistrict
//                category: $pendingCategory
//                tile: $pendingTileName
//                uploadedAt: ${Date()}
//                latitude: $lat
//                longitude: $lng
//            """.trimIndent()
//
//                val infoMeta = File().apply {
//                    name = "info_${timestamp}.txt"
//                    parents = listOf(tileFolderId)
//                }
//                driveService.files()
//                    .create(infoMeta, ByteArrayContent.fromString("text/plain", infoText))
//                    .execute()
//
//                tempFile.delete()
//
//                runOnUiThread {
//
//                    // 👉 HIDE LOADING
//                    loadingDialog.dismiss()
//
//                    // SHOW SUCCESS POPUP
//                    AlertDialog.Builder(this)
//                        .setTitle("Upload complete")
//                        .setMessage(
//                            "Folder: /$pendingDistrict/$pendingCategory/$pendingTileName\n" +
//                                    "File: $fileName\nLocation: $lat , $lng"
//                        )
//                        .setPositiveButton("OK", null)
//                        .show()
//
//                    // 👉 CLEAR FIELDS
//                    spinnerDistrict.setSelection(0)
//                    spinnerCategory.setText("")
////                    spinnerTileName.setText("")
//                    imageUri = null
//                }
//
//            } catch (e: Exception) {
//                e.printStackTrace()
//                runOnUiThread {
//
//                    // 👉 HIDE LOADING ON ERROR
//                    loadingDialog.dismiss()
//
//                    Toast.makeText(this, "Upload failed: ${e.message}", Toast.LENGTH_LONG).show()
//                }
//            }
//        }
//    }
//
//    // -----------------------------
//    // Create or get folder dynamically with cache
//    // -----------------------------
//    private fun getOrCreateFolderCached(folderName: String, parentId: String? = null): String {
//        val key = (parentId ?: "root") + "/" + folderName
//        folderCache[key]?.let { return it }
//        val id = getOrCreateFolder(folderName, parentId)
//        folderCache[key] = id
//        return id
//    }
//
//    private fun getOrCreateFolder(folderName: String, parentId: String? = null): String {
//        val query = buildString {
//            append("mimeType='application/vnd.google-apps.folder' and name='${escapeForQuery(folderName)}' and trashed=false")
//            if (parentId != null) append(" and '$parentId' in parents")
//        }
//        val result = driveService.files().list()
//            .setQ(query)
//            .setSpaces("drive")
//            .setFields("files(id,name)")
//            .execute()
//        if (!result.files.isNullOrEmpty()) return result.files[0].id
//
//        val folder = File().apply {
//            name = folderName
//            mimeType = "application/vnd.google-apps.folder"
//            if (parentId != null) parents = listOf(parentId)
//        }
//        return driveService.files().create(folder).execute().id
//    }
//
//    private fun escapeForQuery(raw: String): String = raw.replace("'", "\\'")
//}
package com.example.adstracking

import android.Manifest
import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.location.Geocoder
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.widget.ArrayAdapter
import android.widget.LinearLayout
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.AppCompatEditText
import androidx.appcompat.widget.AppCompatSpinner
import androidx.exifinterface.media.ExifInterface
import com.google.android.gms.location.LocationServices
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.*
import kotlin.concurrent.thread

class MainActivity : AppCompatActivity() {

    private var imageUri: Uri? = null // Uri of the original photo taken by the camera

    // REMOVED: private lateinit var driveService: Drive

    private var pendingTileName = ""
    private var pendingDistrict = ""
    private var pendingCategory = ""

    private lateinit var spinnerDistrict: AppCompatSpinner
    private lateinit var spinnerCategory: AppCompatEditText

    private lateinit var loadingDialog: AlertDialog

    // -----------------------------
    // Permissions launcher
    // -----------------------------
    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { }

    // -----------------------------
    // Camera launcher
    // -----------------------------
    private val cameraLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == RESULT_OK && imageUri != null) {
                // No need for Drive check now, proceed directly to location and save
                getLocationAndSave()
            } else {
                Toast.makeText(this, "Camera cancelled", Toast.LENGTH_SHORT).show()
            }
        }

    // REMOVED: Google Sign-In launcher & related Drive functions

    @SuppressLint("MissingInflatedId", "MissingPermission")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)

        // Request necessary permissions
        val permissionsToRequest = mutableListOf(
            Manifest.permission.CAMERA,
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )

        // On Android 13 (API 33) and above, we don't need WRITE_EXTERNAL_STORAGE for MediaStore.
        // If targeting older APIs and need general file access, this might be needed.
        // For simple local saving to public gallery, MediaStore is preferred.

        permissionLauncher.launch(permissionsToRequest.toTypedArray())

        // Spinners
        spinnerDistrict = findViewById<AppCompatSpinner>(R.id.spinnerDistrict)
        spinnerCategory = findViewById<AppCompatEditText>(R.id.etCampaign)

        val districts = listOf(
            "Select District",
            "Alluri Sitharama Raju",
            // ... (rest of your district list)
            "Vizianagaram",
            "West Godavari",
            "YSR Kadapa"
        )

        spinnerDistrict.adapter =
            ArrayAdapter(this, android.R.layout.simple_spinner_item, districts).apply {
                setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
            }

        // Tile/layout click listeners
        val tileIds = listOf(
            R.id.tileTeam to "Hoardings/Unipoles",
            R.id.tileTarget to "Pillar Boards",
            R.id.tileAnalytics to "Auto Backs",
            R.id.tileRewards to "Digital Wall Printings" ,
            R.id.swachaa to "Swachha Radhas",
            R.id.centerMedians to "Center Medians",
        )

        tileIds.forEach { (id, name) ->
            findViewById<LinearLayout>(id).setOnClickListener {

                val district = spinnerDistrict.selectedItem?.toString() ?: ""
                val category = spinnerCategory.text?.toString() ?: ""
                if (district == "Select District" || category.isEmpty()) {
                    Toast.makeText(this, "Please select District and Category first", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }

                pendingTileName = name
                pendingDistrict = district
                pendingCategory = category

                openCamera()
            }
        }

        loadingDialog = AlertDialog.Builder(this)
            .setView(layoutInflater.inflate(R.layout.loading_layout, null)) // Assume you have a simple loading_layout
            .setCancelable(false)
            .create()

    }

    // REMOVED: checkAndInitDriveService
    // REMOVED: startGoogleSignIn
    // REMOVED: initDriveService

    // -----------------------------
    // Open Camera
    // -----------------------------
    private fun openCamera() {
        // We still use MediaStore to get a temporary Uri for the camera to save the photo to
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.TITLE, "IMG_${System.currentTimeMillis()}")
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
        }
        imageUri = contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
        val intent = Intent(MediaStore.ACTION_IMAGE_CAPTURE).apply {
            putExtra(MediaStore.EXTRA_OUTPUT, imageUri)
        }
        cameraLauncher.launch(intent)
    }

    // -----------------------------
    // Get Location & Save Locally
    // -----------------------------
    @SuppressLint("MissingPermission")
    private fun getLocationAndSave() {
        val fused = LocationServices.getFusedLocationProviderClient(this)
        fused.lastLocation.addOnSuccessListener { loc ->
            val lat = loc?.latitude ?: 0.0
            val lng = loc?.longitude ?: 0.0
            val alt = loc?.altitude ?: 0.0
            val time = if (loc?.time != null && loc.time > 0) loc.time else System.currentTimeMillis()
            processImageAndSaveLocally(lat, lng, alt, time)
        }.addOnFailureListener {
            // Proceed with save even if location fails, using default values
            processImageAndSaveLocally(0.0, 0.0, 0.0, System.currentTimeMillis())
        }
    }

    // -----------------------------
    // Process Image & Save Locally
    // -----------------------------
    private fun processImageAndSaveLocally(lat: Double, lng: Double, alt: Double, timeMillis: Long) {

        val imgUri = imageUri ?: run {
            Toast.makeText(this, "Image URI missing", Toast.LENGTH_SHORT).show()
            return
        }

        // 👉 SHOW LOADING
        runOnUiThread { loadingDialog.show() }

        thread {
            try {
                // 1. Copy original content to a temporary, mutable file for processing
                val tempFile = File.createTempFile("processed_img", ".jpg", cacheDir)
                contentResolver.openInputStream(imgUri).use { input ->
                    FileOutputStream(tempFile).use { out ->
                        input?.copyTo(out)
                    }
                }

                // 2. **DRAW THE LOCATION OVERLAY**
                val addressString = getAddressFromLatLng(this, lat, lng)
                drawLocationOverlayOnImage(
                    tempFile.absolutePath,
                    lat,
                    lng,
                    alt,
                    timeMillis,
                    addressString
                )

                // 3. **WRITE EXIF GPS DATA**
                val exif = ExifInterface(tempFile.absolutePath)
                if (lat != 0.0 || lng != 0.0) {
                    exif.setLatLong(lat, lng)
                    exif.setAttribute(ExifInterface.TAG_GPS_ALTITUDE, String.format(Locale.US, "%.2f", alt))
                    exif.setAttribute(ExifInterface.TAG_GPS_ALTITUDE_REF, "0") // Above Sea Level
                }
                exif.saveAttributes()


                // 4. **SAVE WATERMARKED IMAGE TO PUBLIC GALLERY**
                val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date(timeMillis))
                val fileName = "${pendingDistrict}_${pendingCategory}_${pendingTileName}_${timestamp}.jpg"

                // Create folder structure in file name: ADS-TRACKING/District/Category/Tile
                val subFolderPath = "ADS-TRACKING/${pendingDistrict}/${pendingCategory}/${pendingTileName}"

                val contentValues = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                    put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
                    // Use RELATIVE_PATH to create the folder structure inside Pictures
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + File.separator + subFolderPath)
                    } else {
                        // Fallback for older devices (requires WRITE_EXTERNAL_STORAGE)
                        // This path will only work if the permission is granted
                        val pictureDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
                        val folder = File(pictureDir, subFolderPath)
                        if (!folder.exists()) folder.mkdirs()
                        put(MediaStore.Images.Media.DATA, File(folder, fileName).absolutePath)
                    }
                }

                // Insert a new item into the MediaStore
                val finalImageUri = contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)

                finalImageUri?.let { uri ->
                    // Write the content of the processed temp file to the final destination URI
                    contentResolver.openOutputStream(uri)?.use { outputStream ->
                        tempFile.inputStream().copyTo(outputStream)
                    }
                }

                // Clean up temp file and original camera URI (which is now redundant)
                tempFile.delete()
                contentResolver.delete(imgUri, null, null) // Delete the empty file the camera initially created

                runOnUiThread {
                    // 👉 HIDE LOADING
                    loadingDialog.dismiss()

                    // SHOW SUCCESS POPUP
                    AlertDialog.Builder(this)
                        .setTitle("Save Complete")
                        .setMessage(
                            "Image saved to device:\n" +
                                    "Folder: Pictures/$subFolderPath\n" +
                                    "File: $fileName\nLocation: $lat , $lng"
                        )
                        .setPositiveButton("OK", null)
                        .show()

                    // 👉 CLEAR FIELDS
                    spinnerDistrict.setSelection(0)
                    spinnerCategory.setText("")
                    imageUri = null
                }

            } catch (e: Exception) {
                e.printStackTrace()
                runOnUiThread {

                    // 👉 HIDE LOADING ON ERROR
                    loadingDialog.dismiss()
                    Toast.makeText(this, "Save failed: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    // -----------------------------
    // Geocoder function to get address (NO CHANGE)
    // -----------------------------
    private fun getAddressFromLatLng(context: Context, lat: Double, lng: Double): String {
        if (lat == 0.0 && lng == 0.0) return "Address not available"
        return try {
            val geocoder = Geocoder(context, Locale.getDefault())
            // Deprecated in API 33, but functional for broad support
            @Suppress("DEPRECATION")
            val addresses = geocoder.getFromLocation(lat, lng, 1)
            if (addresses?.isNotEmpty() == true) {
                val address = addresses[0]
                // Example of creating a concise address line
                val addressLine = address.getAddressLine(0) ?: ""
                val locality = address.locality ?: ""
                val postalCode = address.postalCode ?: ""
                return "$addressLine, $locality $postalCode"
            } else {
                return "Address not found for coordinates"
            }
        } catch (e: Exception) {
            e.printStackTrace()
            return "Geocoding error: ${e.message}"
        }
    }


    // -----------------------------
    // Function to draw the overlay text on the image (NO CHANGE)
    // -----------------------------
    // -----------------------------
    // Function to draw the overlay text on the image (UPDATED for better visibility and layout)
    // -----------------------------
    private fun drawLocationOverlayOnImage(
        filePath: String,
        lat: Double,
        lng: Double,
        alt: Double,
        timeMillis: Long,
        address: String
    ) {
        val options = BitmapFactory.Options().apply { inMutable = true }
        val bitmap = BitmapFactory.decodeFile(filePath, options) ?: return

        val canvas = Canvas(bitmap)

        // --- Configuration ---
        val scaleFactor = bitmap.width / 1000f // Scale text size based on image width
        val padding = 20f * scaleFactor
        val smallTextSize = 15f * scaleFactor
        val largeTextSize = 24f * scaleFactor // Larger text for the address line
        val smallLineHeight = smallTextSize * 1.5f
        val largeLineHeight = largeTextSize * 1.3f

        // Push the block right to the bottom edge
        val bottomMargin = 0f
        val left = padding

        // --- Paints ---
        // Paint for small text (Lat/Long/Time)
        val smallTextPaint = Paint().apply {
            color = Color.WHITE
            textSize = smallTextSize
            isAntiAlias = true
            typeface = Typeface.DEFAULT_BOLD
            setShadowLayer(5f, 1f, 1f, Color.BLACK)
        }

        // Paint for large text (Address)
        val largeTextPaint = Paint().apply {
            color = Color.WHITE
            textSize = largeTextSize
            isAntiAlias = true
            typeface = Typeface.DEFAULT_BOLD
            setShadowLayer(5f, 1f, 1f, Color.BLACK)
        }

        // Paint for Background Box (Semi-transparent Black)
        val bgPaint = Paint().apply {
            color = Color.parseColor("#80000000") // 50% opacity black
            style = Paint.Style.FILL
        }

        // --- Data Formatting ---
        val localTime = SimpleDateFormat("HH:mm:ss a", Locale.getDefault()).format(Date(timeMillis))
        val localDate = SimpleDateFormat("EEEE, MMMM d, yyyy", Locale.getDefault()).format(Date(timeMillis))
        val latString = "Latitude: ${String.format(Locale.US, "%.6f", lat)}"
        val lngString = "Longitude: ${String.format(Locale.US, "%.6f", lng)}"
        val altTimeString = "Altitude: ${String.format(Locale.US, "%.2f", alt)} meters, Local Time: $localTime"
        val dateString = "Date: $localDate"

        // Use a concise address for the large text line
        // NOTE: The Geocoder result might be long, but we keep it to one line like the sample image.
        val addressLine = address.substringBeforeLast(", India").trim() // Simplifies the address slightly

        val infoLines = listOf(
            latString,
            lngString,
            altTimeString,
            dateString
        )

        // --- Calculate Dimensions ---
        val bounds = Rect()

        // 1. Calculate the height of the Address block (1 large line + padding)
        val addressBlockHeight = largeLineHeight + padding

        // 2. Calculate the height of the details block (4 small lines + padding)
        val detailsBlockHeight = infoLines.size * smallLineHeight + padding

        // 3. Total Height
        val boxHeight = addressBlockHeight + detailsBlockHeight

        // 4. Calculate Max Width (use the longest line for the box width)
        var maxWidth = 0f
        largeTextPaint.getTextBounds(addressLine, 0, addressLine.length, bounds)
        maxWidth = bounds.width().toFloat()

        infoLines.forEach { line ->
            smallTextPaint.getTextBounds(line, 0, line.length, bounds)
            if (bounds.width().toFloat() > maxWidth) maxWidth = bounds.width().toFloat()
        }
        val boxWidth = maxWidth + 2 * padding // Max width of text + left/right padding

        // --- Drawing ---

        // 1. Draw the Background Box (covers the bottom section of the image)
        val top = bitmap.height - bottomMargin - boxHeight
        val right = left + boxWidth
        val bottom = bitmap.height - bottomMargin

        canvas.drawRect(left, top, right, bottom, bgPaint)

        // 2. Draw the Address Line (Large Text, Top of the block)
        var currentY = top + padding + largeTextSize
        canvas.drawText(addressLine, left + padding / 2, currentY, largeTextPaint)

        // 3. Draw a separator line (Optional, for visual distinction)
        // currentY += largeLineHeight - (smallTextSize * 0.5f) // Adjust Y for next block start

        // 4. Draw Location Details (Small Text, below the address)
        currentY += largeLineHeight
        infoLines.forEach { line ->
            canvas.drawText(line, left + padding / 2, currentY, smallTextPaint)
            currentY += smallLineHeight
        }

        // Save the modified bitmap back to the temp file
        FileOutputStream(filePath).use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 95, out)
        }
    }
}