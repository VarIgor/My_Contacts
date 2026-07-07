package edu.example.mycontacts.helper

import edu.example.mycontacts.model.Contact

interface OnOrderChangedListener {
    fun onOrderChanged(contacts: List<Contact>)
}