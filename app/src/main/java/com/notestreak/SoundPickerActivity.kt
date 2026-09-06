package com.notestreak

import android.app.Activity
import android.content.Intent
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.notestreak.databinding.ActivitySoundPickerBinding
import com.notestreak.databinding.ItemSoundBinding

class SoundPickerActivity : AppCompatActivity() {

    data class SoundItem(val name: String, val uri: Uri?)

    private lateinit var binding: ActivitySoundPickerBinding
    private var currentRingtone: Ringtone? = null
    private var selectedUriStr: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySoundPickerBinding.inflate(layoutInflater)
        setContentView(binding.root)

        selectedUriStr = intent.getStringExtra("EXTRA_CURRENT_URI")

        val sounds = mutableListOf<SoundItem>()
        sounds.add(SoundItem("Default", RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)))
        sounds.add(SoundItem("Silent", null))

        val ringtoneManager = RingtoneManager(this)
        ringtoneManager.setType(RingtoneManager.TYPE_NOTIFICATION or RingtoneManager.TYPE_RINGTONE)
        val cursor = ringtoneManager.cursor

        while (cursor.moveToNext()) {
            val title = cursor.getString(RingtoneManager.TITLE_COLUMN_INDEX)
            val uriStr = cursor.getString(RingtoneManager.URI_COLUMN_INDEX) + "/" + cursor.getString(RingtoneManager.ID_COLUMN_INDEX)
            sounds.add(SoundItem(title, Uri.parse(uriStr)))
        }

        val adapter = SoundAdapter(sounds)
        binding.rvSounds.layoutManager = LinearLayoutManager(this)
        binding.rvSounds.adapter = adapter

        binding.btnBack.setOnClickListener { finish() }
        binding.btnSave.setOnClickListener {
            val resIntent = Intent().apply {
                putExtra("EXTRA_SELECTED_URI", selectedUriStr)
            }
            setResult(Activity.RESULT_OK, resIntent)
            finish()
        }
    }

    override fun onPause() {
        super.onPause()
        currentRingtone?.stop()
    }

    inner class SoundAdapter(private val items: List<SoundItem>) : RecyclerView.Adapter<SoundAdapter.SoundViewHolder>() {
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): SoundViewHolder {
            return SoundViewHolder(ItemSoundBinding.inflate(LayoutInflater.from(parent.context), parent, false))
        }
        override fun onBindViewHolder(holder: SoundViewHolder, position: Int) {
            holder.bind(items[position])
        }
        override fun getItemCount() = items.size

        inner class SoundViewHolder(private val b: ItemSoundBinding) : RecyclerView.ViewHolder(b.root) {
            fun bind(item: SoundItem) {
                b.tvSoundName.text = item.name
                val itemUriStr = item.uri?.toString() ?: ""
                val isSelected = (selectedUriStr ?: "") == itemUriStr
                b.radioBtn.isChecked = isSelected

                b.root.setOnClickListener {
                    selectedUriStr = itemUriStr
                    notifyDataSetChanged()
                }

                b.btnPlay.setOnClickListener {
                    currentRingtone?.stop()
                    selectedUriStr = itemUriStr
                    notifyDataSetChanged()
                    if (item.uri != null) {
                        currentRingtone = RingtoneManager.getRingtone(this@SoundPickerActivity, item.uri)
                        currentRingtone?.play()
                    }
                }
            }
        }
    }
}
