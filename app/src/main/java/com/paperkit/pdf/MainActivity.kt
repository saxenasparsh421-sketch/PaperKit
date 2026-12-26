package com.paperkit.pdf

import android.content.ContentValues
import android.graphics.BitmapFactory
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val ink=Color(0xFF11152B)
private val muted=Color(0xFF858BA3)
private val blue=Color(0xFF596BFF)
private val violet=Color(0xFF9B5DE5)
private val bg=Color(0xFFF5F6FC)

class MainActivity:ComponentActivity(){
 private val vault by lazy { File(filesDir,"paperkit_vault").apply{mkdirs()} }
 override fun onCreate(savedInstanceState:Bundle?){
  super.onCreate(savedInstanceState)
  PDFBoxResourceLoader.init(applicationContext)
  window.statusBarColor=android.graphics.Color.rgb(245,246,252)
  window.navigationBarColor=android.graphics.Color.rgb(245,246,252)
  window.decorView.systemUiVisibility=android.view.View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or android.view.View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
  setContent { AppUI() }
 }
 @Composable fun AppUI(){
  var tab by remember { mutableStateOf("Home") }
  var history by remember { mutableStateOf(listFiles()) }
  var selected by remember { mutableStateOf(setOf<String>()) }
  var message by remember { mutableStateOf("") }
  var busy by remember { mutableStateOf(false) }
  var tool by remember { mutableStateOf("Images to PDF") }
  var previewFile by remember { mutableStateOf<File?>(null) }
  val scope= rememberCoroutineScope()
  fun runProcess(kind:String, uris:List<Uri>, option:String){
   scope.launch{
    busy=true
    message="Processing…"
    try{
     process(kind,uris,option)
     history=listFiles()
     message="PDF saved in History"
    }catch(e:Exception){message=e.message?: "Could not process this file"}
    finally{busy=false}
   }
  }
  val imagePicker=rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()){ u->
   if(u.isNotEmpty()) askOption("Images to PDF","Page size, orientation, JPEG quality (example: A4,portrait,86)","A4,portrait,86"){option->runProcess("Images to PDF",u,option)}
  }
  val pdfPicker=rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()){ u->
   if(u.isNotEmpty()){
    val defaults=when(tool){
     "Merge PDFs"->(1..u.size).joinToString(",")
     "Extract pages"->"1"
     "Compress PDF"->"120,70"
     "Organise pages"->"all|0"
     else->""
    }
    val hint=when(tool){
     "Merge PDFs"->"PDF order by file number (example: 2,1,3)"
     "Extract pages"->"Pages to extract (example: 1,3-5)"
     "Compress PDF"->"Resolution DPI, JPEG quality (example: 120,70)"
     "Organise pages"->"Page order and rotation (example: 3,1,2|90). Use all|0 for unchanged order."
     else->""
    }
    askOption(tool,hint,defaults){option->runProcess(tool,u,option)}
   }
  }
  MaterialTheme(colorScheme=lightColorScheme(primary=blue,background=bg,surface=Color.White)){
   Scaffold(containerColor=bg,bottomBar={NavigationBar(containerColor=Color.White){listOf("Home","Tools","History").forEachIndexed{i,s->NavigationBarItem(selected=tab==s,onClick={tab=s;history=listFiles()},icon={Icon(listOf(Icons.Rounded.Home,Icons.Rounded.AutoAwesome,Icons.Rounded.FolderOpen)[i],null)},label={Text(s)})}}}){p->
    Column(Modifier.fillMaxSize().padding(p)){
     Row(Modifier.fillMaxWidth().padding(20.dp),verticalAlignment=Alignment.CenterVertically){
      Box(Modifier.size(46.dp).clip(RoundedCornerShape(15.dp)).background(Brush.linearGradient(listOf(blue,violet))),contentAlignment=Alignment.Center){Icon(Icons.Rounded.Description,null,tint=Color.White)}
      Spacer(Modifier.width(12.dp));Column(Modifier.weight(1f)){Text("PaperKit",fontSize=23.sp,fontWeight=FontWeight.Black,color=ink);Text("YOUR PDF STUDIO",fontSize=10.sp,letterSpacing=2.sp,color=muted)}
      Icon(Icons.Rounded.AutoAwesome,null,tint=violet)
     }
     when(tab){
      "Home"->LazyColumn(contentPadding=PaddingValues(horizontal=18.dp),verticalArrangement=Arrangement.spacedBy(14.dp)){
       item{Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Brush.linearGradient(listOf(blue,violet,Color(0xFF20B9C6)))).padding(22.dp)){Column{Text("YOUR DOCUMENTS,\nUNDER CONTROL.",fontSize=26.sp,lineHeight=30.sp,fontWeight=FontWeight.Black,color=Color.White);Text("A colourful, simple studio for every PDF task.",color=Color.White);Spacer(Modifier.height(16.dp));Button(onClick={tab="Tools"},colors=ButtonDefaults.buttonColors(containerColor=Color.White,contentColor=blue)){Text("Explore tools");Icon(Icons.Rounded.ArrowForward,null)}}}}
       item{Text("Quick actions",fontSize=20.sp,fontWeight=FontWeight.Bold,color=ink)}
       items(toolNames){name->ToolCard(name){tool=name;if(name=="Images to PDF")imagePicker.launch("image/*")else pdfPicker.launch(arrayOf("application/pdf"))}}
       item{Row(verticalAlignment=Alignment.CenterVertically){Text("Your library  •  "+history.size+" PDFs",Modifier.weight(1f),fontWeight=FontWeight.Bold,color=ink);TextButton(onClick={tab="History"}){Text("View all")}}}
      }
      "Tools"->LazyColumn(contentPadding=PaddingValues(18.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){item{Text("All tools",fontSize=26.sp,fontWeight=FontWeight.Black,color=ink);Text("Native Android document tools",color=muted)};items(toolNames){name->ToolCard(name){tool=name;if(name=="Images to PDF")imagePicker.launch("image/*")else pdfPicker.launch(arrayOf("application/pdf"))}}}
      else->Column(Modifier.fillMaxSize().padding(horizontal=18.dp)){
       Text("Your history",fontSize=26.sp,fontWeight=FontWeight.Black,color=ink);Text(history.size.toString()+" documents saved on this device",color=muted)
       Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){OutlinedButton(onClick={selected=history.map{it.name}.toSet()},modifier=Modifier.weight(1f)){Text("Select all")};OutlinedButton(onClick={selected=emptySet();history=listFiles()},modifier=Modifier.weight(1f)){Text("Refresh")}}
       Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){OutlinedButton(onClick={selected.forEach{File(vault,it).delete()};selected=emptySet();history=listFiles()},enabled=selected.isNotEmpty(),modifier=Modifier.weight(1f)){Text("Delete")};Button(onClick={try{var count=0;selected.forEach{name->history.firstOrNull{it.name==name}?.let{export(it);count++}};message=count.toString()+" file(s) exported to Downloads/PaperKit"}catch(e:Exception){message=e.message?:"Export failed"}},enabled=selected.isNotEmpty(),modifier=Modifier.weight(1f)){Icon(Icons.Rounded.Download,null);Text("Export")}}
       LazyColumn(verticalArrangement=Arrangement.spacedBy(8.dp)){items(history,key={it.name}){f->Surface(shape=RoundedCornerShape(16.dp),color=Color.White){Row(Modifier.fillMaxWidth().clickable{selected=if(f.name in selected)selected-f.name else selected+f.name}.padding(12.dp),verticalAlignment=Alignment.CenterVertically){Checkbox(f.name in selected,{v->selected=if(v)selected+f.name else selected-f.name});Icon(Icons.Rounded.PictureAsPdf,null,tint=Color(0xFFFF647C));Spacer(Modifier.width(10.dp));Column(Modifier.weight(1f)){Text(f.name,fontWeight=FontWeight.SemiBold,color=ink);Text((f.length()/1024).toString()+" KB  •  "+SimpleDateFormat("dd MMM, hh:mm",Locale.getDefault()).format(Date(f.lastModified())),fontSize=11.sp,color=muted)};IconButton(onClick={previewFile=f}){Icon(Icons.Rounded.Visibility,null,tint=blue)}}}}}
      }
     }
     if(message.isNotBlank())Text(message,Modifier.padding(16.dp),color=Color(0xFF0C9C8B),fontSize=12.sp)
     if(busy)LinearProgressIndicator(Modifier.fillMaxWidth(),color=blue)
    }
   }
  }
  previewFile?.let{file->PreviewDialog(file){previewFile=null}}
 }
 @Composable private fun PreviewDialog(file:File,onDismiss:()->Unit){
  var bitmap by remember(file){mutableStateOf<Bitmap?>(null)}
  var failed by remember(file){mutableStateOf(false)}
  LaunchedEffect(file){
   try{bitmap=withContext(Dispatchers.IO){renderPreview(file)}}catch(_:Exception){failed=true}
  }
  AlertDialog(
   onDismissRequest=onDismiss,
   title={Text(file.name,maxLines=1,fontWeight=FontWeight.Bold)},
   text={
    Column(horizontalAlignment=Alignment.CenterHorizontally){
     when{
      bitmap!=null->Image(bitmap!!.asImageBitmap(),contentDescription="PDF first page",modifier=Modifier.fillMaxWidth().heightIn(max=520.dp),contentScale=ContentScale.Fit)
      failed->Text("Preview is unavailable for this PDF.",color=muted)
      else->CircularProgressIndicator()
     }
     Text("First page preview",fontSize=11.sp,color=muted)
    }
   },
   confirmButton={TextButton(onClick=onDismiss){Text("Close")}}
  )
 }
 private fun renderPreview(file:File):Bitmap?{
  val fd=ParcelFileDescriptor.open(file,ParcelFileDescriptor.MODE_READ_ONLY)
  fd.use{descriptor->PdfRenderer(descriptor).use{renderer->
   if(renderer.pageCount==0)return null
   val page=renderer.openPage(0)
   try{
    val width=720
    val height=(width.toFloat()*page.height/page.width).toInt().coerceAtLeast(1)
    val image=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888)
    image.eraseColor(android.graphics.Color.WHITE)
    page.render(image,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
    return image
   }finally{page.close()}
  }}
 }
 private val toolNames=listOf("Images to PDF","Merge PDFs","Extract pages","Compress PDF","Organise pages")
 @Composable private fun ToolCard(name:String,onClick:()->Unit){
  val icons=listOf(Icons.Rounded.Image,Icons.Rounded.Merge,Icons.Rounded.ContentCut,Icons.Rounded.Compress,Icons.Rounded.AutoFixHigh)
  val i=toolNames.indexOf(name).coerceAtLeast(0)
  Surface(onClick=onClick,shape=RoundedCornerShape(20.dp),color=Color.White,tonalElevation=2.dp){Row(Modifier.fillMaxWidth().padding(16.dp),verticalAlignment=Alignment.CenterVertically){Box(Modifier.size(48.dp).clip(RoundedCornerShape(15.dp)).background(listOf(Color(0xFFFFE8DC),Color(0xFFE4E9FF),Color(0xFFF0E4FF),Color(0xFFDDF7F2),Color(0xFFFFE8EF))[i]),contentAlignment=Alignment.Center){Icon(icons[i],null,tint=listOf(Color(0xFFFF8A55),blue,violet,Color(0xFF0AA68E),Color(0xFFE75C78))[i])};Spacer(Modifier.width(14.dp));Text(name,Modifier.weight(1f),fontWeight=FontWeight.Bold,color=ink);Icon(Icons.Rounded.ChevronRight,null,tint=muted)}}
 }
 private fun listFiles()=vault.listFiles{it.extension.equals("pdf",true)}?.sortedByDescending{it.lastModified()}?:emptyList()
 private fun askOption(title:String,hint:String,defaultValue:String,onDone:(String)->Unit){
  val field=android.widget.EditText(this).apply{
   setSingleLine(true)
   setText(defaultValue)
   this.hint=hint
   setPadding(28,20,28,20)
  }
  android.app.AlertDialog.Builder(this)
   .setTitle(title)
   .setMessage(hint)
   .setView(field)
   .setNegativeButton("Cancel",null)
   .setPositiveButton("Continue"){_,_->onDone(field.text.toString().trim())}
   .show()
 }
 private suspend fun process(kind:String,uris:List<Uri>,option:String=""){
  require(uris.isNotEmpty()){"No file selected."}
  withContext(Dispatchers.IO){
   val out=File(vault,"PaperKit_"+System.currentTimeMillis()+".pdf")
   try{
   when(kind){
    "Images to PDF"->{
     val settings=option.split(",").map{it.trim()}
     val size=settings.getOrNull(0)?.lowercase(Locale.US) ?: "a4"
     val landscape=settings.getOrNull(1)?.equals("landscape",true)==true
     val quality=(settings.getOrNull(2)?.toIntOrNull()?:86).coerceIn(40,100)
     val base=if(size=="letter") Pair(612f,792f) else Pair(595f,842f)
     val pageW=if(landscape)base.second else base.first
     val pageH=if(landscape)base.first else base.second
     PDDocument().use{doc->
      uris.forEach{u->
       val bmp=decodeImage(u)
       try{
        val page=PDPage(PDRectangle(pageW,pageH));doc.addPage(page)
        val bytes=ByteArrayOutputStream().use{stream->bmp.compress(Bitmap.CompressFormat.JPEG,quality,stream);stream.toByteArray()}
        val img=com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject.createFromByteArray(doc,bytes,"paperkit_image")
        val scale=minOf((pageW-36f)/img.width,(pageH-36f)/img.height)
        val w=img.width*scale;val h=img.height*scale
        PDPageContentStream(doc,page).use{it.drawImage(img,(pageW-w)/2f,(pageH-h)/2f,w,h)}
       }finally{bmp.recycle()}
      }
      doc.save(out)
     }
    }
    "Merge PDFs"->{
     require(uris.size>=2){"Choose at least two PDFs."}
     val order=parsePages(option,uris.size)
     require(order.size==uris.size){"Include every selected file exactly once in the merge order."}
     PDDocument().use{dst->
      order.forEach{index->
       val tmp=copyUri(uris[index])
       try{PDDocument.load(tmp).use{src->for(i in 0 until src.numberOfPages)dst.importPage(src.getPage(i))}}
       finally{tmp.delete()}
      }
      dst.save(out)
     }
    }
    "Extract pages"->{
     val tmp=copyUri(uris.first())
     try{PDDocument.load(tmp).use{src->
      val indexes=parsePages(option,src.numberOfPages)
      require(indexes.isNotEmpty()){"Select at least one page."}
      PDDocument().use{dst->indexes.forEach{dst.importPage(src.getPage(it))};dst.save(out)}
     }}finally{tmp.delete()}
    }
    "Organise pages"->{
     val tmp=copyUri(uris.first())
     try{PDDocument.load(tmp).use{src->
      val parts=option.split("|")
      val indexes=parsePages(parts.getOrElse(0){"all"},src.numberOfPages)
      val rotation=(parts.getOrNull(1)?.toIntOrNull()?:0)
      require(rotation in listOf(0,90,180,270)){"Rotation must be 0, 90, 180 or 270."}
      require(indexes.isNotEmpty()){"Keep at least one page."}
      PDDocument().use{dst->
       indexes.forEach{index->
        val page=dst.importPage(src.getPage(index))
        page.rotation=(src.getPage(index).rotation+rotation)%360
       }
       dst.save(out)
      }
     }}finally{tmp.delete()}
    }
    "Compress PDF"->{
     val parts=option.split(",")
     val dpi=(parts.getOrNull(0)?.trim()?.toIntOrNull()?:120).coerceIn(60,180)
     val quality=(parts.getOrNull(1)?.trim()?.toIntOrNull()?:70).coerceIn(35,92)
     val tmp=copyUri(uris.first())
     try{compressRasterPdf(tmp,out,dpi,quality)}finally{tmp.delete()}
    }
    else->error("Unknown PDF tool.")
   }
   }catch(e:Exception){out.delete();throw e}
  }
 }
 private fun parsePages(specification:String,total:Int):List<Int>{
  val spec=specification.substringBefore("|").trim()
  if(spec.isBlank()||spec.equals("all",true))return (0 until total).toList()
  val result=linkedSetOf<Int>()
  spec.split(",").forEach{part->
   val match=Regex("^(\\d+)(?:-(\\d+))?$").matchEntire(part.trim())?:error("Invalid page range: "+part)
   val first=match.groupValues[1].toInt()
   val last=match.groupValues[2].ifEmpty{first.toString()}.toInt()
   require(first>=1&&last>=first&&last<=total){"Pages must be between 1 and "+total+"."}
   for(n in first..last)result.add(n-1)
  }
  return result.toList()
 }
 private fun compressRasterPdf(source:File,destination:File,dpi:Int,quality:Int){
  val descriptor=ParcelFileDescriptor.open(source,ParcelFileDescriptor.MODE_READ_ONLY)
  descriptor.use{fd->PdfRenderer(fd).use{renderer->
   PDDocument.load(source).use{original->PDDocument().use{target->
    require(renderer.pageCount>0){"PDF contains no pages."}
    for(index in 0 until renderer.pageCount){
     val rendered=renderer.openPage(index)
     try{
      val width=(rendered.width*dpi/72f).toInt().coerceIn(1,1800)
      val height=(rendered.height*dpi/72f).toInt().coerceIn(1,2400)
      val bitmap=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888)
      bitmap.eraseColor(android.graphics.Color.WHITE)
      rendered.render(bitmap,null,null,PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
      try{
       val bytes=ByteArrayOutputStream().use{stream->bitmap.compress(Bitmap.CompressFormat.JPEG,quality,stream);stream.toByteArray()}
       val sourcePage=original.getPage(index)
       val box=sourcePage.mediaBox
       val rotated=sourcePage.rotation%180!=0
       val pageW=if(rotated)box.height else box.width
       val pageH=if(rotated)box.width else box.height
       val page=PDPage(PDRectangle(pageW,pageH));target.addPage(page)
       val image=com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject.createFromByteArray(target,bytes,"compressed_page")
       PDPageContentStream(target,page).use{it.drawImage(image,0f,0f,pageW,pageH)}
      }finally{bitmap.recycle()}
     }finally{rendered.close()}
    }
    target.save(destination)
   }}
  }}
 }
 private fun decodeImage(uri:Uri):Bitmap{
  val bounds=BitmapFactory.Options().apply{inJustDecodeBounds=true}
  contentResolver.openInputStream(uri).use{BitmapFactory.decodeStream(it,null,bounds)}
  var sample=1
  while(bounds.outWidth/sample>2400||bounds.outHeight/sample>2400)sample*=2
  val options=BitmapFactory.Options().apply{inSampleSize=sample.coerceAtLeast(1)}
  return contentResolver.openInputStream(uri).use{BitmapFactory.decodeStream(it,null,options)}
   ?:error("Could not decode one of the selected images.")
 }
 private fun copyUri(u:Uri):File{
  val f=File(cacheDir,"src_"+System.nanoTime()+".pdf")
  contentResolver.openInputStream(u).use{input->requireNotNull(input){"Cannot read selected file."};f.outputStream().use{input.copyTo(it)}}
  return f
 }
 private fun export(f:File){
  if(android.os.Build.VERSION.SDK_INT<android.os.Build.VERSION_CODES.Q)error("Downloads export requires Android 10 or later.")
  val values=ContentValues().apply{
   put(MediaStore.Downloads.DISPLAY_NAME,f.name)
   put(MediaStore.Downloads.MIME_TYPE,"application/pdf")
   put(MediaStore.Downloads.RELATIVE_PATH,Environment.DIRECTORY_DOWNLOADS+"/PaperKit")
   put(MediaStore.Downloads.IS_PENDING,1)
  }
  val uri=contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,values)?:error("Could not create a file in Downloads/PaperKit.")
  try{
   val output=contentResolver.openOutputStream(uri)?:error("Could not open the exported file.")
   output.use{stream->f.inputStream().use{it.copyTo(stream)}}
   val done=ContentValues().apply{put(MediaStore.Downloads.IS_PENDING,0)}
   contentResolver.update(uri,done,null,null)
  }catch(e:Exception){
   contentResolver.delete(uri,null,null)
   throw e
  }
}
}