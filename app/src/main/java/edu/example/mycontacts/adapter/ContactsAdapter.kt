package edu.example.mycontacts.adapter

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.AccelerateInterpolator
import android.view.animation.Animation
import android.view.animation.AnimationUtils
import android.view.animation.DecelerateInterpolator
import android.widget.ImageButton
import android.widget.LinearLayout
import androidx.databinding.DataBindingUtil
import androidx.recyclerview.widget.AsyncListDiffer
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

    private val differ = AsyncListDiffer(this, DiffUtilCallback())
    private var expandedPosition = RecyclerView.NO_POSITION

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

    override fun getItemId(position: Int): Long = differ.currentList[position].id

    override fun getItemCount(): Int = differ.currentList.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ContactViewHolder {
        val binding = DataBindingUtil.inflate<ContactListItemBinding>(
            LayoutInflater.from(parent.context),
            R.layout.contact_list_item,
            parent,
            false
        )
        return ContactViewHolder(binding, clickListener)
    }

    override fun onBindViewHolder(holder: ContactViewHolder, position: Int) {
        val contact = differ.currentList[position]
        val isExpanded = position == expandedPosition
        holder.bind(contact, isExpanded)
    }

    override fun onRowMoved(fromPosition: Int, toPosition: Int) {
        if (fromPosition == toPosition) return

        if (!isDragging) isDragging = true

        val item = differ.currentList.removeAt(fromPosition)
        differ.currentList.add(toPosition, item)
        notifyItemMoved(fromPosition, toPosition)
    }

    override fun onDragFinished() {
        isDragging = false

        val updated = differ.currentList.mapIndexed { index, contact ->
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
                val contact = differ.currentList[position]
                clickListener.onContactDelete(contact)
            }

            ItemTouchHelper.RIGHT -> {
                val contact = differ.currentList[position]
                clickListener.onContactEdit(contact, position)
            }
        }
    }

    fun toggleMenu(contact: Contact) {
        val position = differ.currentList.indexOf(contact)
        if (position == -1) return

        val previousPosition = expandedPosition
        expandedPosition = if (expandedPosition == position) {
            RecyclerView.NO_POSITION
        } else {
            position
        }

        if (previousPosition != RecyclerView.NO_POSITION) {
            notifyItemChanged(previousPosition)
        }
        if (expandedPosition != RecyclerView.NO_POSITION) {
            notifyItemChanged(expandedPosition)
        }
    }

    private fun applyListUpdate(newList: List<Contact>) {
        val diff = DiffUtil.calculateDiff(ContactListDiff(differ.currentList, newList))
        differ.submitList(newList)
        diff.dispatchUpdatesTo(this)
    }

    private fun applyPendingListIfPresent() {
        val list = pendingList ?: return
        pendingList = null
        applyListUpdate(list)
    }

    class DiffUtilCallback : DiffUtil.ItemCallback<Contact>() {
        override fun areItemsTheSame(oldItem: Contact, newItem: Contact): Boolean =
            oldItem.id == newItem.id

        override fun areContentsTheSame(oldItem: Contact, newItem: Contact): Boolean =
            oldItem == newItem
    }

    class ContactViewHolder(
        private val binding: ContactListItemBinding,
        private val clickListener: OnContactClickListener
    ) : RecyclerView.ViewHolder(binding.root) {

        private val menuLayout: LinearLayout = binding.root.findViewById(R.id.menuLayout)
        private val arrowButton: ImageButton = binding.root.findViewById(R.id.arrowButton)

        fun bind(contact: Contact, isExpanded: Boolean) {
            binding.contact = contact
            binding.clickListener = clickListener
            binding.isExpanded = isExpanded
            binding.executePendingBindings()

            menuLayout.clearAnimation()
            arrowButton.clearAnimation()

            animateMenu(isExpanded)
        }

        private fun animateMenu(isExpanded: Boolean) {
            if (isExpanded) {
                menuLayout.visibility = View.VISIBLE
                val expandAnimation = AnimationUtils.loadAnimation(itemView.context, R.anim.expand_menu)
                menuLayout.startAnimation(expandAnimation)
                arrowButton.animate()
                    .rotation(180f)
                    .setDuration(400)
                    .setInterpolator(DecelerateInterpolator())
                    .start()
            } else {
                val collapseAnimation = AnimationUtils.loadAnimation(itemView.context, R.anim.collapse_menu)
                collapseAnimation.setAnimationListener(object : Animation.AnimationListener {
                    override fun onAnimationStart(animation: Animation) {}
                    override fun onAnimationRepeat(animation: Animation) {}
                    override fun onAnimationEnd(animation: Animation) {
                        menuLayout.visibility = View.GONE
                    }
                })
                menuLayout.startAnimation(collapseAnimation)
                arrowButton
                    .animate()
                    .rotation(0f)
                    .setDuration(300)
                    .setInterpolator(AccelerateInterpolator())
                    .start()
            }
        }
    }
}