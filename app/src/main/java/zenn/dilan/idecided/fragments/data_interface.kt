package zenn.dilan.idecided.fragments

interface DataReceiver {
    fun onDataReceived(title: String, ratingValue: Float)
}
