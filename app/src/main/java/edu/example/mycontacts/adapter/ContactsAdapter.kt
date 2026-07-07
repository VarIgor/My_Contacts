package edu.example.mycontacts.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.databinding.DataBindingUtil
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.RecyclerView
import edu.example.mycontacts.R
import edu.example.mycontacts.databinding.ContactListItemBinding
import edu.example.mycontacts.helper.ItemTouchHelpersContract
import edu.example.mycontacts.helper.OnContactClickListener
import edu.example.mycontacts.helper.OnOrderChangedListener
import edu.example.mycontacts.model.Contact

class ContactsAdapter(
    private val clickListener: OnContactClickListener,
    private val orderListener: OnOrderChangedListener
) : RecyclerView.Adapter<ContactsAdapter.ContactViewHolder>(),
    ItemTouchHelpersContract {

    private val contacts = mutableListOf<Contact>()

    private var isDragging = false
    private var pendingList: List<Contact>? = null

    init {
        setHasStableIds(true)
    }

    fun submitList(newList: List<Contact>) {
        if (isDragging) {
            pendingList = newList
            return
        }

        applyListUpdate(newList)
    }

    override fun getItemId(position: Int): Long = contacts[position].id

    override fun getItemCount(): Int = contacts.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ContactViewHolder {
        val binding = DataBindingUtil.inflate<ContactListItemBinding>(
            LayoutInflater.from(parent.context),
            R.layout.contact_list_item,
            parent,
            false
        )
        return ContactViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ContactViewHolder, position: Int) {
        val contact = contacts[position]
        holder.binding.contact = contact
        holder.binding.executePendingBindings()

        holder.itemView.setOnClickListener {
            if (!isDragging) {
                clickListener.onContactClick(contact)
            }
        }
    }

    override fun onRowMoved(fromPosition: Int, toPosition: Int) {
        if (fromPosition == toPosition) return

        if (!isDragging) isDragging = true

        val item = contacts.removeAt(fromPosition)
        contacts.add(toPosition, item)
        notifyItemMoved(fromPosition, toPosition)
    }

    override fun onDragFinished() {
        isDragging = false

        val updated = contacts.mapIndexed { index, contact ->
            contact.copy(displayOrder = index)
        }

        orderListener.onOrderChanged(updated)

        applyPendingListIfPresent()
    }

    override fun onItemDismiss(viewHolder: RecyclerView.ViewHolder, direction: Int) {
        val position = viewHolder.absoluteAdapterPosition
        if (position == RecyclerView.NO_POSITION) return

        when (direction) {
            ItemTouchHelper.LEFT -> {
                val contact = contacts[position]
                clickListener.onContactDelete(contact)
            }
            ItemTouchHelper.RIGHT -> {
                val contact = contacts[position]
                clickListener.onContactEdit(contact, position)
            }
        }
    }

    private fun applyListUpdate(newList: List<Contact>) {
        val diff = DiffUtil.calculateDiff(ContactListDiff(contacts, newList))
        contacts.apply {
            clear()
            addAll(newList)
        }
        diff.dispatchUpdatesTo(this)
    }

    private fun applyPendingListIfPresent() {
        val list = pendingList ?: return
        pendingList = null
        applyListUpdate(list)
    }

    class ContactViewHolder(val binding: ContactListItemBinding) :
        RecyclerView.ViewHolder(binding.root)
}