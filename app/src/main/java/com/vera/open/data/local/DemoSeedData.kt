package com.vera.open.data.local

import com.vera.open.data.model.ActivityEvent
import com.vera.open.data.model.AppSettings
import com.vera.open.data.model.AutomationScene
import com.vera.open.data.model.BusinessInsight
import com.vera.open.data.model.BusinessProfile
import com.vera.open.data.model.CampaignPost
import com.vera.open.data.model.ChatMessage
import com.vera.open.data.model.ChatRole
import com.vera.open.data.model.CustomerInquiry
import com.vera.open.data.model.CustomerReview
import com.vera.open.data.model.DeviceType
import com.vera.open.data.model.EnergyPoint
import com.vera.open.data.model.EventCategory
import com.vera.open.data.model.EventSeverity
import com.vera.open.data.model.HvacMode
import com.vera.open.data.model.InquiryIntent
import com.vera.open.data.model.OptimizationCheck
import com.vera.open.data.model.PostStatus
import com.vera.open.data.model.ReviewStatus
import com.vera.open.data.model.SceneAction
import com.vera.open.data.model.SmartDevice
import com.vera.open.data.model.TriggerType
import com.vera.open.data.model.VeraSnapshot

object DemoSeedData {

    fun defaultSnapshot(): VeraSnapshot = VeraSnapshot(
        devices = defaultDevices(),
        scenes = defaultScenes(),
        events = defaultEvents(),
        energySeries = defaultEnergySeries(),
        reviews = defaultReviews(),
        inquiries = defaultInquiries(),
        posts = defaultPosts(),
        profile = defaultProfile(),
        insights = defaultInsights(),
        messages = defaultMessages(),
        settings = AppSettings()
    )

    fun defaultDevices(): List<SmartDevice> = listOf(
        SmartDevice(
            id = "dev_light_showroom",
            name = "Showroom Track Lights",
            room = "Showroom",
            type = DeviceType.LIGHT,
            isOn = true,
            brightness = 85,
            colorTempK = 4000,
            powerWatts = 48
        ),
        SmartDevice(
            id = "dev_light_display",
            name = "Window Display Strip",
            room = "Showroom",
            type = DeviceType.LIGHT,
            isOn = true,
            brightness = 92,
            colorTempK = 3000,
            powerWatts = 24
        ),
        SmartDevice(
            id = "dev_light_office",
            name = "Office Ceiling LED",
            room = "Office",
            type = DeviceType.LIGHT,
            isOn = false,
            brightness = 60,
            colorTempK = 4500,
            powerWatts = 0
        ),
        SmartDevice(
            id = "dev_light_living",
            name = "Living Room Lamps",
            room = "Home",
            type = DeviceType.LIGHT,
            isOn = true,
            brightness = 55,
            colorTempK = 2700,
            powerWatts = 18
        ),
        SmartDevice(
            id = "dev_lock_front",
            name = "Front Entrance Lock",
            room = "Entrance",
            type = DeviceType.LOCK,
            isOn = true,
            isLocked = true,
            batteryPct = 88,
            powerWatts = 1
        ),
        SmartDevice(
            id = "dev_lock_back",
            name = "Warehouse Shutter Lock",
            room = "Warehouse",
            type = DeviceType.LOCK,
            isOn = true,
            isLocked = true,
            batteryPct = 74,
            powerWatts = 1
        ),
        SmartDevice(
            id = "dev_ac_main",
            name = "Main Climate AC",
            room = "Showroom",
            type = DeviceType.THERMOSTAT,
            isOn = true,
            currentTemp = 25.5f,
            targetTemp = 22.0f,
            hvacMode = HvacMode.COOL,
            powerWatts = 820
        ),
        SmartDevice(
            id = "dev_ac_home",
            name = "Home Thermostat",
            room = "Home",
            type = DeviceType.THERMOSTAT,
            isOn = false,
            currentTemp = 27.0f,
            targetTemp = 24.0f,
            hvacMode = HvacMode.AUTO,
            powerWatts = 0
        ),
        SmartDevice(
            id = "dev_cam_entrance",
            name = "Entrance Door Cam",
            room = "Entrance",
            type = DeviceType.CAMERA,
            isOn = true,
            motionDetected = false,
            isRecording = true,
            powerWatts = 7
        ),
        SmartDevice(
            id = "dev_cam_counter",
            name = "Counter Security Cam",
            room = "Showroom",
            type = DeviceType.CAMERA,
            isOn = true,
            motionDetected = true,
            isRecording = true,
            powerWatts = 6
        ),
        SmartDevice(
            id = "dev_sensor_door",
            name = "Door Contact Sensor",
            room = "Entrance",
            type = DeviceType.SENSOR,
            isOn = true,
            motionDetected = false,
            batteryPct = 95
        ),
        SmartDevice(
            id = "dev_plug_signage",
            name = "Outdoor Glow Sign",
            room = "Entrance",
            type = DeviceType.PLUG,
            isOn = true,
            powerWatts = 65
        )
    )

    fun defaultScenes(): List<AutomationScene> = listOf(
        AutomationScene(
            id = "scene_morning_open",
            name = "Morning Open",
            description = "Turn on showroom lights, glow sign, and cool AC to 22°C before opening.",
            triggerType = TriggerType.TIME,
            triggerSummary = "Daily at 09:00 AM",
            isEnabled = true,
            actions = listOf(
                SceneAction("dev_light_showroom", "Showroom Track Lights", "ON", "90"),
                SceneAction("dev_light_display", "Window Display Strip", "ON", "100"),
                SceneAction("dev_plug_signage", "Outdoor Glow Sign", "ON"),
                SceneAction("dev_ac_main", "Main Climate AC", "SET_TEMP", "22.0")
            ),
            lastRunLabel = "Today, 09:00 AM"
        ),
        AutomationScene(
            id = "scene_closing_lock",
            name = "Closing Lockdown",
            description = "Switch off non-essential lights, lock both doors, and arm security.",
            triggerType = TriggerType.VOICE,
            triggerSummary = "\"Hey Vera, closing time\"",
            isEnabled = true,
            actions = listOf(
                SceneAction("dev_light_showroom", "Showroom Track Lights", "OFF"),
                SceneAction("dev_light_office", "Office Ceiling LED", "OFF"),
                SceneAction("dev_plug_signage", "Outdoor Glow Sign", "OFF"),
                SceneAction("dev_lock_front", "Front Entrance Lock", "LOCK"),
                SceneAction("dev_lock_back", "Warehouse Shutter Lock", "LOCK"),
                SceneAction("dev_ac_main", "Main Climate AC", "OFF")
            ),
            lastRunLabel = "Yesterday, 09:30 PM"
        ),
        AutomationScene(
            id = "scene_energy_saver",
            name = "Energy Saver",
            description = "Dim showroom lights to 45% and raise AC target to 25°C during quiet hours.",
            triggerType = TriggerType.SENSOR,
            triggerSummary = "No motion for 20 min",
            isEnabled = true,
            actions = listOf(
                SceneAction("dev_light_showroom", "Showroom Track Lights", "DIM", "45"),
                SceneAction("dev_ac_main", "Main Climate AC", "SET_TEMP", "25.0")
            ),
            lastRunLabel = "Today, 02:15 PM"
        ),
        AutomationScene(
            id = "scene_evening_home",
            name = "Evening Welcome",
            description = "Warm living room lamps to 60% and set home thermostat to 23°C.",
            triggerType = TriggerType.MANUAL,
            triggerSummary = "One-tap manual scene",
            isEnabled = true,
            actions = listOf(
                SceneAction("dev_light_living", "Living Room Lamps", "ON", "60"),
                SceneAction("dev_ac_home", "Home Thermostat", "SET_TEMP", "23.0")
            ),
            lastRunLabel = "2 days ago"
        )
    )

    fun defaultEvents(): List<ActivityEvent> = listOf(
        ActivityEvent(
            id = "ev_1",
            timestampLabel = "2m ago",
            category = EventCategory.SECURITY,
            title = "Motion at Counter Camera",
            detail = "Brief movement detected inside Showroom zone.",
            severity = EventSeverity.WARNING
        ),
        ActivityEvent(
            id = "ev_2",
            timestampLabel = "18m ago",
            category = EventCategory.BUSINESS,
            title = "New 5-star review received",
            detail = "Karthik R. left a review on Google Maps. AI draft reply ready.",
            severity = EventSeverity.SUCCESS
        ),
        ActivityEvent(
            id = "ev_3",
            timestampLabel = "42m ago",
            category = EventCategory.AI,
            title = "Vera AI drafted 2 replies",
            detail = "Queued for your approval — nothing is posted automatically.",
            severity = EventSeverity.INFO
        ),
        ActivityEvent(
            id = "ev_4",
            timestampLabel = "1h ago",
            category = EventCategory.HOME,
            title = "Energy Saver adjusted AC",
            detail = "Raised Main Climate AC target to 25°C during quiet hours.",
            severity = EventSeverity.INFO
        )
    )

    fun defaultEnergySeries(): List<EnergyPoint> = listOf(
        EnergyPoint("Mon", 11.4f),
        EnergyPoint("Tue", 10.2f),
        EnergyPoint("Wed", 12.1f),
        EnergyPoint("Thu", 9.8f),
        EnergyPoint("Fri", 13.4f),
        EnergyPoint("Sat", 14.0f),
        EnergyPoint("Sun", 8.6f)
    )

    fun defaultReviews(): List<CustomerReview> = listOf(
        CustomerReview(
            id = "rev_1",
            author = "Karthik Raj",
            rating = 5,
            comment = "Clean store, friendly staff, and quick billing. The evening ambience is great!",
            platform = "Google Maps",
            timestampLabel = "18m ago",
            status = ReviewStatus.PENDING,
            aiDraftReply = "Thank you so much, Karthik! We're delighted you enjoyed the ambience and quick service. Looking forward to welcoming you back soon!"
        ),
        CustomerReview(
            id = "rev_2",
            author = "Priya Shankar",
            rating = 4,
            comment = "Good product variety and fair pricing. Weekend queue took about 10 minutes.",
            platform = "Google Maps",
            timestampLabel = "3h ago",
            status = ReviewStatus.PENDING,
            aiDraftReply = "Thanks for visiting and sharing your feedback, Priya! We're glad you liked the selection and pricing. We're adding an express checkout lane on weekends to cut wait times."
        ),
        CustomerReview(
            id = "rev_3",
            author = "Arjun Menon",
            rating = 2,
            comment = "Item I called about was out of stock when I reached at 7 PM.",
            platform = "Google Maps",
            timestampLabel = "Yesterday",
            status = ReviewStatus.PENDING,
            aiDraftReply = "We're genuinely sorry for the inconvenience, Arjun. That shouldn't have happened. Please message or call us directly and we'll hold the item for you on priority with our next restock."
        ),
        CustomerReview(
            id = "rev_4",
            author = "Divya Krishnan",
            rating = 5,
            comment = "Always fresh stock and very responsive on WhatsApp for order inquiries!",
            platform = "Google Maps",
            timestampLabel = "2 days ago",
            status = ReviewStatus.POSTED,
            aiDraftReply = "Thank you, Divya! Happy our team could help quickly on WhatsApp.",
            postedReply = "Thank you, Divya! Happy our team could help quickly on WhatsApp. See you again soon!"
        )
    )

    fun defaultInquiries(): List<CustomerInquiry> = listOf(
        CustomerInquiry(
            id = "inq_1",
            customerName = "Meena Suresh",
            channel = "Google Chat",
            message = "Hi, are you open this Sunday evening and do you have gift combos under ₹1,000?",
            timestampLabel = "10m ago",
            intent = InquiryIntent.HOURS,
            aiDraftReply = "Hi Meena! Yes, we're open Sunday from 10:00 AM to 8:30 PM. We have curated gift combos starting at ₹699, and we can reserve one for pickup if you'd like!"
        ),
        CustomerInquiry(
            id = "inq_2",
            customerName = "Vignesh K",
            channel = "WhatsApp Bridge",
            message = "Can I book a bulk order of 25 boxes for next Friday?",
            timestampLabel = "35m ago",
            intent = InquiryIntent.BOOKING,
            aiDraftReply = "Hello Vignesh! Yes, we handle bulk orders of 25 boxes with advance notice. I've flagged this for our manager to confirm custom pricing and delivery slot today.",
            needsEscalation = true
        ),
        CustomerInquiry(
            id = "inq_3",
            customerName = "Ananya Iyer",
            channel = "Google Chat",
            message = "Do you accept UPI and card payments for delivery orders?",
            timestampLabel = "2h ago",
            intent = InquiryIntent.PRICING,
            aiDraftReply = "Hi Ananya! Yes, we accept UPI, all major debit/credit cards, and cash on delivery.",
            resolved = true
        )
    )

    fun defaultPosts(): List<CampaignPost> = listOf(
        CampaignPost(
            id = "post_1",
            title = "Weekend Express Savings",
            caption = "Step in this Fri–Sun for 15% off curated essentials! Open 9:30 AM – 9:30 PM. Reserve via chat and skip the queue.",
            offerTag = "15% OFF",
            status = PostStatus.SCHEDULED,
            scheduledFor = "Fri, 05:30 PM",
            brightnessAdjust = 0.08f,
            contrastAdjust = 1.15f,
            saturationAdjust = 1.12f
        ),
        CampaignPost(
            id = "post_2",
            title = "New Evening Hours Update",
            caption = "By popular request, we're staying open until 9:30 PM on weekdays with bright, comfortable walk-in service!",
            offerTag = "UPDATE",
            status = PostStatus.DRAFT,
            scheduledFor = "Draft",
            brightnessAdjust = 0.04f,
            contrastAdjust = 1.08f,
            saturationAdjust = 1.05f
        )
    )

    fun defaultProfile(): BusinessProfile = BusinessProfile(
        name = "Kaveri Smart Store",
        category = "Retail & Home Goods",
        address = "42 Anna Nagar Main Rd, Chennai",
        hours = "Mon–Sat: 9:30 AM – 9:30 PM · Sun: 10:00 AM – 8:30 PM",
        phone = "+91 44 2621 0192",
        description = "Neighborhood smart store offering curated home essentials, quick pickup, UPI billing, and same-day local delivery.",
        categories = listOf("Home Goods Store", "Gift Shop", "Local Pickup"),
        checks = listOf(
            OptimizationCheck("chk_hours", "Verified business hours", "Special holiday hours updated.", 20, true),
            OptimizationCheck("chk_desc", "AI-search friendly description", "Includes neighborhood, services, and payment modes.", 20, true),
            OptimizationCheck("chk_photos", "Recent enhanced storefront photos", "Add 3+ high-contrast photos taken in the last 30 days.", 20, false),
            OptimizationCheck("chk_reviews", "Reply rate above 90%", "3 pending reviews waiting for your approval.", 25, false),
            OptimizationCheck("chk_posts", "Weekly offer update published", "Keep Google & Maps profile fresh for local discovery.", 15, true)
        )
    )

    fun defaultInsights(): List<BusinessInsight> = listOf(
        BusinessInsight(
            id = "ins_1",
            title = "Avg Review Rating",
            metricValue = "4.7 ★",
            deltaLabel = "+0.3 this month",
            detail = "Fast human-approved replies boosted repeat customer sentiment.",
            actionLabel = "View Reviews"
        ),
        BusinessInsight(
            id = "ins_2",
            title = "Discovery Views",
            metricValue = "3,420",
            deltaLabel = "+24% vs last week",
            detail = "Google Maps & AI search impressions rose after your weekend offer post.",
            actionLabel = "Boost Post"
        ),
        BusinessInsight(
            id = "ins_3",
            title = "Energy Saved",
            metricValue = "18.4 kWh",
            deltaLabel = "−14% this week",
            detail = "Energy Saver automation dimmed idle showroom lights automatically.",
            actionLabel = "Tune Scene"
        ),
        BusinessInsight(
            id = "ins_4",
            title = "Avg Reply Time",
            metricValue = "11 min",
            deltaLabel = "Top 10% locally",
            detail = "AI-drafted inquiry responses cut customer wait time dramatically.",
            actionLabel = "Open Chats"
        )
    )

    fun defaultMessages(): List<ChatMessage> = listOf(
        ChatMessage(
            id = "msg_welcome",
            role = ChatRole.ASSISTANT,
            text = "Vanakkam! I'm Vera — your open-source Smart Home & Business AI Hub. Try commands in English or Tamil:\n• \"Turn off office lights\" / \"விளக்கு off\"\n• \"Set AC to 23°C\"\n• \"Run Closing Lockdown\"\n• \"Draft a weekend offer post\"\n• \"Show pending reviews\"",
            timestampLabel = "Now",
            providerLabel = "Vera Local AI"
        )
    )
}
