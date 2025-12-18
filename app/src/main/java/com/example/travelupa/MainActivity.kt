package com.example.travelupa

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.flow.Flow
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.room.*
import coil.compose.rememberAsyncImagePainter
import com.example.travelupa.ui.theme.TravelupaTheme
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch
import java.io.File

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        FirebaseApp.initializeApp(this)

        val db = DatabaseProvider.getDatabase(this)
        val tempatDao = db.tempatWisataDao()

        setContent {
            TravelupaTheme {
                val tempatList by tempatDao
                    .getAllTempat()
                    .collectAsStateWithLifecycle(initialValue = emptyList())

                Surface(modifier = Modifier.fillMaxSize()) {
                    AppNavigation(tempatList, tempatDao)
                }
            }
        }
    }
}

@Composable
fun AppNavigation(
    tempatList: List<TempatWisataEntity>,
    dao: TempatWisataDao
) {
    val navController = rememberNavController()
    val currentUser = FirebaseAuth.getInstance().currentUser

    NavHost(navController, startDestination = "rekomendasi") {

        composable("rekomendasi") {
            RekomendasiTempatScreen(
                tempatList,
                dao,
                onOpenCamera = {
                    navController.navigate("camera")
                }
            )
        }

        composable("camera") {
            CameraScreen(
                onImageCaptured = { path ->
                    navController.previousBackStackEntry
                        ?.savedStateHandle
                        ?.set("imagePath", path)

                    navController.popBackStack()
                },
                onBack = { navController.popBackStack() }
            )
        }
    }

}

@Composable
fun RekomendasiTempatScreen(
    tempatList: List<TempatWisataEntity>,
    dao: TempatWisataDao,
    onOpenCamera: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val navController = rememberNavController()
    var showDialog by remember { mutableStateOf(false) }

    val imagePath =
        navController.currentBackStackEntry
            ?.savedStateHandle
            ?.get<String>("imagePath")

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(onClick = onOpenCamera) {
                Icon(Icons.Default.Add, null)
            }
        }
    ) { padding ->

        LazyColumn(
            modifier = Modifier
                .padding(padding)
                .padding(16.dp)
        ) {
            items(tempatList) { tempat ->
                Card(
                    modifier = Modifier.fillMaxWidth().padding(8.dp)
                ) {
                    Column {
                        Image(
                            painter = rememberAsyncImagePainter(File(tempat.imagePath)),
                            contentDescription = null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(200.dp),
                            contentScale = ContentScale.Crop
                        )

                        Column(Modifier.padding(16.dp)) {
                            Text(tempat.nama, style = MaterialTheme.typography.h6)
                            Text(tempat.deskripsi)
                        }
                    }
                }
            }
        }
    }

    if (imagePath != null) {
        TambahTempatDialog(
            onDismiss = {},
            onSave = { nama, deskripsi ->
                scope.launch {
                    dao.insert(
                        TempatWisataEntity(
                            nama = nama,
                            deskripsi = deskripsi,
                            imagePath = imagePath
                        )
                    )
                }
            }
        )
    }
}


@Composable
fun TambahTempatDialog(
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit
) {
    var nama by remember { mutableStateOf("") }
    var deskripsi by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tambah Tempat Wisata") },
        text = {
            Column {
                OutlinedTextField(
                    value = nama,
                    onValueChange = { nama = it },
                    label = { Text("Nama Tempat") }
                )
                OutlinedTextField(
                    value = deskripsi,
                    onValueChange = { deskripsi = it },
                    label = { Text("Deskripsi") }
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSave(nama, deskripsi) }) {
                Text("Simpan")
            }
        }
    )
}

@Composable
fun GreetingScreen(onNavigateNext: () -> Unit) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "Selamat Datang di Travelupa!",
                style = MaterialTheme.typography.h4,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(16.dp))
            Button(onClick = onNavigateNext) {
                Text("Mulai Sekarang")
            }
        }
    }
}

@Composable
fun LoginScreen(onLoginSuccess: () -> Unit) {
    val scope = rememberCoroutineScope()
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.Center
    ) {
        OutlinedTextField(email, { email = it }, label = { Text("Email") })
        OutlinedTextField(password, { password = it }, label = { Text("Password") })

        Spacer(Modifier.height(16.dp))

        Button(onClick = {
            scope.launch {
                FirebaseAuth.getInstance()
                    .signInWithEmailAndPassword(email, password)
                onLoginSuccess()
            }
        }) {
            Text("Login")
        }
    }
}

@Entity(tableName = "tempat_wisata")
data class TempatWisataEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nama: String,
    val deskripsi: String,
    val imagePath: String // 🔥 path foto CameraX
)

@Dao
interface TempatWisataDao {

    @Insert
    suspend fun insert(tempat: TempatWisataEntity)

    @Query("SELECT * FROM tempat_wisata")
    fun getAllTempat(): Flow<List<TempatWisataEntity>>

    @Delete
    suspend fun delete(tempat: TempatWisataEntity)
}


@Database(entities = [TempatWisataEntity::class], version = 2)
abstract class AppDatabase : RoomDatabase() {
    abstract fun tempatWisataDao(): TempatWisataDao
}

object DatabaseProvider {
    private var INSTANCE: AppDatabase? = null

    fun getDatabase(context: android.content.Context): AppDatabase =
        INSTANCE ?: synchronized(this) {
            Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "travelupa_db"
            ).build().also { INSTANCE = it }
        }
}

@Composable
fun CameraScreen(
    onImageCaptured: (String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = context as LifecycleOwner

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        if (!granted) {
            Toast.makeText(
                context,
                "Camera permission is required",
                Toast.LENGTH_SHORT
            ).show()
            onBack()
        }
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    if (!hasCameraPermission) return

    val imageCapture = remember {
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .build()
    }

    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { ctx ->
            val previewView = PreviewView(ctx)

            val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
            cameraProviderFuture.addListener({
                val cameraProvider = cameraProviderFuture.get()

                val preview = Preview.Builder().build().apply {
                    setSurfaceProvider(previewView.surfaceProvider)
                }

                try {
                    cameraProvider.unbindAll()
                    cameraProvider.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        preview,
                        imageCapture
                    )
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }, ContextCompat.getMainExecutor(ctx))

            previewView
        }
    )

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.BottomCenter
    ) {
        Button(
            modifier = Modifier.padding(16.dp),
            onClick = {
                val file = File(
                    context.filesDir,
                    "IMG_${System.currentTimeMillis()}.jpg"
                )

                val options =
                    ImageCapture.OutputFileOptions.Builder(file).build()

                imageCapture.takePicture(
                    options,
                    ContextCompat.getMainExecutor(context),
                    object : ImageCapture.OnImageSavedCallback {
                        override fun onImageSaved(
                            outputFileResults: ImageCapture.OutputFileResults
                        ) {
                            onImageCaptured(file.absolutePath)
                        }

                        override fun onError(exception: ImageCaptureException) {
                            exception.printStackTrace()
                        }
                    }
                )
            }
        ) {
            Text("Ambil Foto")
        }
    }
}


