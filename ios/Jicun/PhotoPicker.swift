// 系统相册、相机、照片预览和分享适配：相册只读取用户明确选择的图片。
import PhotosUI
import QuickLook
import SwiftUI
import UniformTypeIdentifiers

@MainActor
struct LibraryPicker: UIViewControllerRepresentable {
    @Environment(\.dismiss) private var dismiss
    let completion: (Result<[StagedPhoto], Error>) -> Void

    func makeUIViewController(context: Context) -> PHPickerViewController {
        var configuration = PHPickerConfiguration()
        configuration.filter = .images
        configuration.selectionLimit = 20
        configuration.selection = .ordered
        configuration.preferredAssetRepresentationMode = .current
        let controller = PHPickerViewController(configuration: configuration)
        controller.delegate = context.coordinator
        return controller
    }

    func updateUIViewController(_ uiViewController: PHPickerViewController, context: Context) {}
    func makeCoordinator() -> Coordinator { Coordinator(parent: self) }

    @MainActor
    final class Coordinator: NSObject, PHPickerViewControllerDelegate {
        private let parent: LibraryPicker
        init(parent: LibraryPicker) { self.parent = parent }

        func picker(_ picker: PHPickerViewController, didFinishPicking results: [PHPickerResult]) {
            parent.dismiss()
            Task {
                var staged: [StagedPhoto] = []
                do {
                    for result in results {
                        let photo = try await Self.copySelection(result.itemProvider)
                        staged.append(photo)
                    }
                    parent.completion(.success(staged))
                } catch {
                    PhotoStore.discard(staged)
                    parent.completion(.failure(error))
                }
            }
        }

        private static func copySelection(_ provider: NSItemProvider) async throws -> StagedPhoto {
            guard let type = provider.registeredTypeIdentifiers.first(where: {
                UTType($0)?.conforms(to: .image) == true
            }) else { throw JicunError.message("所选项目不是可读取的图片。") }
            return try await withCheckedThrowingContinuation { continuation in
                provider.loadFileRepresentation(forTypeIdentifier: type) { url, error in
                    do {
                        if let error { throw error }
                        guard let url else { throw JicunError.message("照片暂时无法下载，请检查 iCloud 照片是否可用。") }
                        // 系统 URL 只在回调中有效，必须先复制，再恢复异步调用。
                        continuation.resume(returning: try PhotoStore.stage(source: url))
                    } catch { continuation.resume(throwing: error) }
                }
            }
        }
    }
}

@MainActor
struct CameraPicker: UIViewControllerRepresentable {
    @Environment(\.dismiss) private var dismiss
    let completion: (Result<[StagedPhoto], Error>) -> Void

    func makeUIViewController(context: Context) -> UIImagePickerController {
        let controller = UIImagePickerController()
        controller.sourceType = .camera
        controller.mediaTypes = [UTType.image.identifier]
        controller.delegate = context.coordinator
        return controller
    }

    func updateUIViewController(_ uiViewController: UIImagePickerController, context: Context) {}
    func makeCoordinator() -> Coordinator { Coordinator(parent: self) }

    @MainActor
    final class Coordinator: NSObject, UINavigationControllerDelegate, UIImagePickerControllerDelegate {
        private let parent: CameraPicker
        init(parent: CameraPicker) { self.parent = parent }

        func imagePickerControllerDidCancel(_ picker: UIImagePickerController) {
            parent.dismiss()
            parent.completion(.success([]))
        }

        func imagePickerController(_ picker: UIImagePickerController,
                                   didFinishPickingMediaWithInfo info: [UIImagePickerController.InfoKey: Any]) {
            let source = info[.imageURL] as? URL
            let image = info[.originalImage] as? UIImage
            // 若系统交付临时文件，先在有效回调内复制，不能等待相机关闭后再读取。
            if let source, let photo = try? PhotoStore.stage(source: source) {
                parent.dismiss()
                parent.completion(.success([photo]))
                return
            }
            parent.dismiss()
            Task {
                do {
                    let photo = try await Task.detached(priority: .userInitiated) {
                        guard let image, let data = image.jpegData(compressionQuality: 1) else {
                            throw JicunError.message("拍摄的照片无法保存，请重新拍摄。")
                        }
                        return try PhotoStore.stage(jpeg: data)
                    }.value
                    parent.completion(.success([photo]))
                } catch { parent.completion(.failure(error)) }
            }
        }
    }
}

@MainActor
struct PhotoThumbnail: View {
    let url: URL?
    var edge: CGFloat = 64
    @State private var image: UIImage?

    var body: some View {
        ZStack {
            RoundedRectangle(cornerRadius: 12).fill(Color(uiColor: .tertiarySystemFill))
            if let image {
                Image(uiImage: image).resizable().scaledToFill()
            } else {
                Image(systemName: "photo").foregroundStyle(.secondary)
            }
        }
        .frame(width: edge, height: edge)
        .clipShape(RoundedRectangle(cornerRadius: 12))
        .accessibilityLabel(image == nil ? "照片暂时不可读取" : "证明照片")
        .task(id: url) {
            image = nil
            guard let url else { return }
            let cgImage = await Task.detached(priority: .utility) { PhotoStore.thumbnail(at: url, edge: 400) }.value
            guard !Task.isCancelled else { return }
            image = cgImage.map { UIImage(cgImage: $0) }
        }
    }
}

struct PhotoPreviewItem: Identifiable {
    let id = UUID()
    let url: URL
}

@MainActor
struct PhotoPreview: UIViewControllerRepresentable {
    let url: URL

    func makeUIViewController(context: Context) -> QLPreviewController {
        let controller = QLPreviewController()
        controller.dataSource = context.coordinator
        return controller
    }

    func updateUIViewController(_ uiViewController: QLPreviewController, context: Context) {}
    func makeCoordinator() -> Coordinator { Coordinator(url: url) }

    @MainActor
    final class Coordinator: NSObject, QLPreviewControllerDataSource {
        let url: URL
        init(url: URL) { self.url = url }
        func numberOfPreviewItems(in controller: QLPreviewController) -> Int { 1 }
        func previewController(_ controller: QLPreviewController, previewItemAt index: Int) -> QLPreviewItem { url as NSURL }
    }
}

@MainActor
struct SharePanel: UIViewControllerRepresentable {
    let url: URL

    func makeUIViewController(context: Context) -> UIActivityViewController {
        UIActivityViewController(activityItems: [url], applicationActivities: nil)
    }

    func updateUIViewController(_ uiViewController: UIActivityViewController, context: Context) {}
}
