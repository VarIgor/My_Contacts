package edu.example.mycontacts.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import edu.example.mycontacts.data.ContactRepository
import edu.example.mycontacts.model.Contact
import edu.example.mycontacts.utils.ValidationUtils
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class ContactViewModel(
    private val repository: ContactRepository
) : ViewModel() {

    private val _allContacts = MutableStateFlow<List<Contact>>(emptyList())
    private val _contacts = MutableStateFlow<List<Contact>>(emptyList())
    val contacts: StateFlow<List<Contact>> = _contacts.asStateFlow()

    private val _showUndoSnackbar = MutableStateFlow<Contact?>(null)
    val showUndoSnackbar: StateFlow<Contact?> = _showUndoSnackbar.asStateFlow()

    private val _simpleMessage = MutableStateFlow<String?>(null)
    val simpleMessage: StateFlow<String?> = _simpleMessage.asStateFlow()

    private var deleteJob: Job? = null
    private var pendingDeleteContact: Contact? = null
    private var isUndoActive = false
    private var currentQuery = ""

    init {
        loadContacts()
    }

    sealed class ValidationResult {
        data class Success(
            val firstName: String,
            val lastName: String,
            val email: String,
            val phoneNumber: String
        ) : ValidationResult()

        data class Error(val message: String) : ValidationResult()
    }

    fun validateFirstName(firstName: String): Boolean {
        return !firstName.isBlank()
    }

    fun validateLastName(lastName: String): Boolean {
        return !lastName.isBlank()
    }

    fun validateEmail(email: String): Boolean {
        return !email.isBlank() && ValidationUtils.isValidEmail(email)
    }

    fun validatePhone(phone: String): Boolean {
        return !phone.isBlank() && ValidationUtils.isValidPhone(phone)
    }

    fun validateContact(
        firstName: String,
        lastName: String,
        email: String,
        phoneNumber: String
    ): ValidationResult {
        if (!validateFirstName(firstName)) {
            return ValidationResult.Error("Введите имя")
        }
        if (!validateLastName(lastName)) {
            return ValidationResult.Error("Введите фамилию")
        }
        if (!validateEmail(email)) {
            return ValidationResult.Error("Введите корректный email")
        }
        if (!validatePhone(phoneNumber)) {
            return ValidationResult.Error("Введите корректный номер телефона")
        }
        return ValidationResult.Success(firstName, lastName, email, phoneNumber)
    }

    fun loadContacts() {
        viewModelScope.launch {
            repository.getAllContacts().collectLatest { contactsList ->
                if (!isUndoActive) {
                    _allContacts.value = contactsList
                    filterContacts(currentQuery)
                }
            }
        }
    }

    fun createContact(
        firstName: String,
        lastName: String,
        email: String,
        phoneNumber: String,
    ) {
        viewModelScope.launch {
            val currentSize = _allContacts.value.size
            val newContact = Contact(
                id = 0,
                firstName = firstName,
                lastName = lastName,
                email = email,
                phoneNumber = phoneNumber,
                displayOrder = currentSize
            )
            repository.addContact(newContact)
            showSimpleMessage("Контакт добавлен")
        }
    }

    fun updateContact(contact: Contact) {
        viewModelScope.launch {
            repository.updateContact(contact)
            showSimpleMessage("Контакт обновлён")
        }
    }

    fun deleteContact(contact: Contact) {
        deleteJob?.cancel()
        pendingDeleteContact = contact
        isUndoActive = true
        _contacts.value = _contacts.value.filter { it.id != contact.id }
        _showUndoSnackbar.value = contact

        deleteJob = viewModelScope.launch {
            delay(3000)
            pendingDeleteContact?.let { contactToDelete ->
                repository.deleteContact(contactToDelete)
                showSimpleMessage("Контакт удалён")
                pendingDeleteContact = null
            }
            _showUndoSnackbar.value = null
            isUndoActive = false
        }
    }

    fun undoDelete(contact: Contact) {
        deleteJob?.cancel()
        deleteJob = null
        _showUndoSnackbar.value = null
        isUndoActive = false

        viewModelScope.launch {
            val freshList = repository.getAllContacts().first()
            _allContacts.value = freshList
            filterContacts(currentQuery)
        }

        pendingDeleteContact = null
        showSimpleMessage("Удаление отменено")
    }

    fun updateContactsOrder(contacts: List<Contact>) {
        viewModelScope.launch {
            repository.updateContacts(contacts)
            _allContacts.value = contacts
            filterContacts(currentQuery)
        }
    }

    fun searchContacts(query: String) {
        currentQuery = query
        filterContacts(query)
    }

    private fun filterContacts(query: String) {
        if (query.isBlank()) {
            _contacts.value = _allContacts.value
        } else {
            val filtered = _allContacts.value.filter { contact ->
                contact.firstName.contains(query, ignoreCase = true) ||
                        contact.lastName.contains(query, ignoreCase = true) ||
                        contact.email.contains(query, ignoreCase = true) ||
                        contact.phoneNumber.contains(query, ignoreCase = true)
            }
            _contacts.value = filtered
        }
    }

    private fun showSimpleMessage(message: String) {
        _simpleMessage.value = message
        viewModelScope.launch {
            delay(2000)
            if (_simpleMessage.value == message) {
                _simpleMessage.value = null
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        deleteJob?.cancel()
    }
}