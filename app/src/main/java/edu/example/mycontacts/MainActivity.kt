package edu.example.mycontacts

import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.appcompat.widget.SearchView
import androidx.databinding.DataBindingUtil
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.DefaultItemAnimator
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.room.Room
import com.google.android.material.snackbar.Snackbar
import edu.example.mycontacts.adapter.ContactsAdapter
import edu.example.mycontacts.data.ContactRepository
import edu.example.mycontacts.data.ContactsAppDatabase
import edu.example.mycontacts.databinding.ActivityMainBinding
import edu.example.mycontacts.model.Contact
import edu.example.mycontacts.helper.ItemMoveCallback
import edu.example.mycontacts.helper.OnContactClickListener
import edu.example.mycontacts.helper.OnOrderChangedListener
import edu.example.mycontacts.ui.dialogs.AddEditContactDialog
import edu.example.mycontacts.ui.viewmodel.ContactViewModel
import edu.example.mycontacts.ui.viewmodel.ContactViewModelFactory
import edu.example.mycontacts.utils.Util
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity(), OnContactClickListener, OnOrderChangedListener {

    private lateinit var binding: ActivityMainBinding
    private lateinit var contactsAdapter: ContactsAdapter
    private lateinit var viewModel: ContactViewModel
    private lateinit var recyclerView: RecyclerView
    private var undoSnackbar: Snackbar? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = DataBindingUtil.setContentView(this, R.layout.activity_main)
        binding.buttonHandler = MainActivityButtonHandler()

        val database = Room.databaseBuilder(
            applicationContext,
            ContactsAppDatabase::class.java,
            Util.DATABASE_NAME
        )
            .addMigrations(ContactsAppDatabase.MIGRATION_1_2)
            .build()

        val repository = ContactRepository(database.getContactDao())
        val factory = ContactViewModelFactory(repository)
        viewModel = ViewModelProvider(this, factory)[ContactViewModel::class.java]

        contactsAdapter = ContactsAdapter(this, this)
        setupRecyclerView()

        val callback = ItemMoveCallback(contactsAdapter)
        val touchHelper = ItemTouchHelper(callback)
        touchHelper.attachToRecyclerView(recyclerView)

        lifecycleScope.launch {
            viewModel.contacts.collect { contacts ->
                contactsAdapter.submitList(contacts)
            }
        }

        lifecycleScope.launch {
            viewModel.showUndoSnackbar.collect { contact ->
                contact?.let { showUndoSnackbar(it) }
            }
        }

        lifecycleScope.launch {
            viewModel.simpleMessage.collect { message ->
                message?.let {
                    Snackbar.make(binding.root, it, Snackbar.LENGTH_SHORT).show()
                }
            }
        }
        setupSearchView()
    }

    private fun setupSearchView() {
        binding.searchView.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
            override fun onQueryTextSubmit(query: String?): Boolean {
                query?.let { viewModel.searchContacts(it) }
                return true
            }

            override fun onQueryTextChange(newText: String?): Boolean {
                viewModel.searchContacts(newText ?: "")
                return true
            }
        })
        binding.searchView.setOnCloseListener {
            viewModel.searchContacts("")
            false
        }
    }

    private fun showUndoSnackbar(contact: Contact) {
        undoSnackbar?.dismiss()

        undoSnackbar = Snackbar.make(
            binding.root,
            "Контакт будет удалён",
            Snackbar.LENGTH_LONG
        ).setAction("Отменить") {
            viewModel.undoDelete(contact)
            undoSnackbar = null
        }

        undoSnackbar?.addCallback(object : Snackbar.Callback() {
            override fun onDismissed(transientBottomBar: Snackbar?, event: Int) {
                super.onDismissed(transientBottomBar, event)
                undoSnackbar = null
            }
        })
        undoSnackbar?.show()
    }

    private fun setupRecyclerView() {
        recyclerView = binding.recyclerView
        recyclerView.layoutManager = LinearLayoutManager(this)
        recyclerView.itemAnimator = DefaultItemAnimator()
        recyclerView.setHasFixedSize(true)
        recyclerView.adapter = contactsAdapter
    }

    fun showAddEditDialog(isUpdate: Boolean, contact: Contact?, position: Int = -1) {
        val dialog = AddEditContactDialog(this, viewModel, isUpdate, contact)
        dialog.show(
            onSave = { firstName, lastName, email, phoneNumber ->
                if (isUpdate && contact != null) {
                    val updateContact = Contact(
                        id = contact.id,
                        firstName = firstName,
                        lastName = lastName,
                        email = email,
                        phoneNumber = phoneNumber,
                        displayOrder = contact.displayOrder
                    )
                    viewModel.updateContact(updateContact)
                } else {
                    viewModel.createContact(firstName, lastName, email, phoneNumber)
                }
            },
            onCancel = {
                if (isUpdate && position != -1) {
                    contactsAdapter.notifyItemChanged(position)
                }
            }
        )
    }

    override fun onContactClick(contact: Contact) {
        showAddEditDialog(true, contact)
    }

    override fun onContactDelete(contact: Contact) {
        viewModel.deleteContact(contact)
    }

    override fun onContactEdit(contact: Contact, position: Int) {
        showAddEditDialog(true, contact, position)
    }

    override fun onOrderChanged(contacts: List<Contact>) {
        viewModel.updateContactsOrder(contacts)
    }

    private fun applyTheme(mode: Int) {
        getSharedPreferences("settings", MODE_PRIVATE)
            .edit()
            .putInt("night_mode", mode)
            .apply()

        AppCompatDelegate.setDefaultNightMode(mode)
        MyApplication.currentNightMode = mode
        recreate()
    }

    private fun showThemeDialog() {
        val options = arrayOf("Системная", "Светлая", "Тёмная")
        val current = when (MyApplication.currentNightMode) {
            AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM -> 0
            AppCompatDelegate.MODE_NIGHT_NO -> 1
            AppCompatDelegate.MODE_NIGHT_YES -> 2
            else -> 0
        }

        AlertDialog.Builder(this)
            .setTitle("Выберите тему")
            .setSingleChoiceItems(options, current) { _, which ->
                val mode = when (which) {
                    0 -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
                    1 -> AppCompatDelegate.MODE_NIGHT_NO
                    else -> AppCompatDelegate.MODE_NIGHT_YES
                }

                applyTheme(mode)

            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    override fun onCreateOptionsMenu(menu: Menu?): Boolean {
        menuInflater.inflate(R.menu.main_menu, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            R.id.action_theme -> showThemeDialog()
        }
        return super.onOptionsItemSelected(item)
    }

    inner class MainActivityButtonHandler() {
        fun onButtonClick() {
            showAddEditDialog(false, null)
        }
    }
}